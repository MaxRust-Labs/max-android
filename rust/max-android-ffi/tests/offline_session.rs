use std::path::PathBuf;
use std::time::{SystemTime, UNIX_EPOCH};

use max_android_ffi::{create_bridge, ClientOptionsDto, FfiError, ResourceProfileDto};
use max_core::SessionRecord;

struct TempDir(PathBuf);

impl TempDir {
    fn new() -> Self {
        let nonce = SystemTime::now()
            .duration_since(UNIX_EPOCH)
            .expect("system clock after Unix epoch")
            .as_nanos();
        let path = std::env::temp_dir().join(format!(
            "maxgram-offline-session-{}-{nonce}",
            std::process::id(),
        ));
        std::fs::create_dir(&path).expect("create isolated SQLite test directory");
        Self(path)
    }
}

impl Drop for TempDir {
    fn drop(&mut self) {
        let _ = std::fs::remove_dir_all(&self.0);
    }
}

#[tokio::test]
async fn imported_session_survives_reopen_but_logout_clears_it() {
    let dir = TempDir::new();
    let options = ClientOptionsDto {
        db_path: dir
            .0
            .join("maxgram.sqlite")
            .to_str()
            .expect("UTF-8 test DB path")
            .to_owned(),
        proxy_url: None,
        device_preset: String::new(),
        user_agent: None,
        device_id: None,
        preserve_deleted_messages: false,
        resource_profile: ResourceProfileDto::Compact,
        connect_timeout_secs: Some(15),
        request_timeout_secs: Some(20),
        max_reconnect_attempts: None,
    };

    let bridge = create_bridge(options.clone())
        .await
        .expect("open empty store");
    assert!(!bridge.has_saved_session().await.expect("read empty store"));

    // Never call connect: only local persistence is under test.
    let mut fixture = SessionRecord::new_random(1_700_000_000_000);
    fixture.login_token = Some("   ".to_owned());
    assert!(bridge
        .import_session_json(serde_json::to_string(&fixture).unwrap())
        .await
        .is_err());
    assert!(!bridge.has_saved_session().await.unwrap());
    fixture.login_token = Some("offline-session-test-fixture".to_owned());
    bridge
        .import_session_json(serde_json::to_string(&fixture).expect("encode synthetic session"))
        .await
        .expect("import synthetic session");
    drop(bridge);

    let reopened = create_bridge(options.clone()).await.expect("reopen store");
    assert!(reopened
        .has_saved_session()
        .await
        .expect("read restored session"));
    reopened.logout().await.expect("log out while disconnected");
    assert!(!reopened
        .has_saved_session()
        .await
        .expect("read signed-out store"));
    drop(reopened);

    let after_logout = create_bridge(options)
        .await
        .expect("reopen signed-out store");
    assert!(matches!(
        after_logout.reconnect_now().await,
        Err(FfiError::NotConnected { .. })
    ));
    after_logout.logout().await.expect("idempotent logout");
    assert!(!after_logout
        .has_saved_session()
        .await
        .expect("check logout persisted"));
}

#[tokio::test]
async fn reaction_outside_cache_window_and_delete_preserve_500_plus_rows() {
    use max_android_ffi::resolve_reactions_changed;
    use max_client::{CachedMessage, ClientCache, SqliteStore};
    use max_proto::payload::{Message, NotifMsgReactionsChanged, Reaction, ReactionCounter};

    let dir = TempDir::new();
    let db_path = dir
        .0
        .join("maxgram_550.sqlite")
        .to_str()
        .expect("UTF-8 test DB path")
        .to_owned();
    let chat_id = 7001_i64;
    let total = 550_i64;

    let sqlite = SqliteStore::open(&db_path)
        .await
        .expect("open SQLite store");
    for id in 1..=total {
        let msg = Message {
            id,
            sender: 100 + (id % 5),
            time: id * 1_000,
            text: format!("synthetic message #{id}"),
            ..Message::default()
        };
        sqlite
            .upsert_message(chat_id, &CachedMessage::sent(msg))
            .await
            .expect("insert synthetic message");
    }

    // Apply reaction to an older message (#120, outside a 128-message tail cache window)
    // and verify payload fallback + SQLite persistence.
    let notif = NotifMsgReactionsChanged {
        chat_id,
        post_id: None,
        message_id: 120,
        total_count: 2,
        counters: vec![ReactionCounter {
            reaction: Reaction::emoji("🔥"),
            count: 2,
        }],
    };
    sqlite
        .apply_reactions_changed(&notif)
        .await
        .expect("persist reaction in SQLite");

    // Simulate cache holding only the newest 128 messages (#423..=#550).
    let mut cache = ClientCache::new();
    let tail_only: Vec<CachedMessage> = (423..=total)
        .map(|id| {
            CachedMessage::sent(Message {
                id,
                sender: 100,
                time: id * 1_000,
                text: format!("synthetic message #{id}"),
                ..Message::default()
            })
        })
        .collect();
    cache.messages.insert(chat_id, tail_only);

    let resolved = resolve_reactions_changed(&cache, &notif);
    assert_eq!(resolved.len(), 1);
    assert_eq!(resolved[0].emoji, "🔥");
    assert_eq!(resolved[0].count, 2);

    // Delete a single message (#300) and close DB.
    sqlite
        .delete_messages(chat_id, &[300])
        .await
        .expect("delete single message");
    drop(sqlite);

    // Reopen through MaxAndroidBridge and paginate across all remaining 549 rows.
    let options = ClientOptionsDto {
        db_path,
        proxy_url: None,
        device_preset: String::new(),
        user_agent: None,
        device_id: None,
        preserve_deleted_messages: false,
        resource_profile: ResourceProfileDto::Compact,
        connect_timeout_secs: Some(15),
        request_timeout_secs: Some(20),
        max_reconnect_attempts: None,
    };
    let bridge = create_bridge(options).await.expect("reopen bridge store");

    let mut collected = Vec::new();
    let mut before_time: Option<i64> = None;
    loop {
        let page = bridge
            .get_messages_local(chat_id, before_time, 100)
            .await
            .expect("paginate SQLite messages");
        if page.is_empty() {
            break;
        }
        before_time = Some(page.first().expect("non-empty page").time_ms);
        collected.splice(0..0, page);
    }

    assert_eq!(collected.len(), 549);
    assert!(!collected.iter().any(|m| m.id == 300));
    let reacted = collected
        .iter()
        .find(|m| m.id == 120)
        .expect("message #120 still present");
    assert_eq!(reacted.reactions.len(), 1);
    assert_eq!(reacted.reactions[0].emoji, "🔥");
    assert_eq!(reacted.reactions[0].count, 2);

    // Also verify get_messages_local_after reads forward without losing rows.
    let after = bridge
        .get_messages_local_after(chat_id, 500_000, 100)
        .await
        .expect("read newer messages");
    assert_eq!(after.len(), 50);
    assert_eq!(after.first().unwrap().id, 501);
    assert_eq!(after.last().unwrap().id, 550);
}
