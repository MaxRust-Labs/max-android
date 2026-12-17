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
        preserve_deleted_messages: false,
        resource_profile: ResourceProfileDto::Compact,
        connect_timeout_secs: Some(15),
        request_timeout_secs: Some(20),
        max_reconnect_attempts: None,
    };

    let bridge = create_bridge(options.clone()).await.expect("open empty store");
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
    assert!(reopened.has_saved_session().await.expect("read restored session"));
    reopened.logout().await.expect("log out while disconnected");
    assert!(!reopened.has_saved_session().await.expect("read signed-out store"));
    drop(reopened);

    let after_logout = create_bridge(options).await.expect("reopen signed-out store");
    assert!(matches!(
        after_logout.reconnect_now().await,
        Err(FfiError::NotConnected { .. })
    ));
    after_logout.logout().await.expect("idempotent logout");
    assert!(!after_logout.has_saved_session().await.expect("check logout persisted"));
}
