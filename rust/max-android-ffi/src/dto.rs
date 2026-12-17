use std::time::Instant;

use max_client::{
    CachedMessage, ClientCache, ClientError, ConnectionState, FtsSearchHit, MessageEditEntry,
    ResourceProfile, SendStatus,
};
use max_core::{Clock, IntegrityBaseline, SystemClock};
use max_proto::payload::{Chat, DevicePreset, Folder, FolderFilter, Message, MessageAttach};

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum FfiError {
    #[error("API error: {detail}")]
    Api { detail: String },
    #[error("Network error: {detail}")]
    Network { detail: String },
    #[error("Authentication error: {detail}")]
    Auth { detail: String },
    #[error("Client is not connected: {detail}")]
    NotConnected { detail: String },
    #[error("Storage error: {detail}")]
    Storage { detail: String },
    #[error("Invalid argument: {detail}")]
    InvalidArgument { detail: String },
    #[error("Client overloaded: {detail}")]
    Overloaded { detail: String },
    #[error("Internal error: {detail}")]
    Internal { detail: String },
}

impl From<ClientError> for FfiError {
    fn from(err: ClientError) -> Self {
        match &err {
            ClientError::Api(tam) => Self::Api {
                detail: tam.user_message().to_owned(),
            },
            ClientError::NotFound { .. } => Self::Api {
                detail: err.to_string(),
            },
            ClientError::NotLoggedIn | ClientError::SessionExpired => Self::Auth {
                detail: err.to_string(),
            },
            ClientError::Disconnected => Self::NotConnected {
                detail: err.to_string(),
            },
            ClientError::Overloaded => Self::Overloaded {
                detail: err.to_string(),
            },
            ClientError::Transport(_)
            | ClientError::Timeout { .. }
            | ClientError::MalformedResponse { .. }
            | ClientError::Http(_) => Self::Network {
                detail: err.to_string(),
            },
            ClientError::Store(_) => Self::Storage {
                detail: err.to_string(),
            },
            ClientError::InvalidArgument(_) => Self::InvalidArgument {
                detail: err.to_string(),
            },
            ClientError::Core(_) | ClientError::Proto(_) => Self::Internal {
                detail: err.to_string(),
            },
            _ => Self::Internal {
                detail: err.to_string(),
            },
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Default, uniffi::Enum)]
pub enum ResourceProfileDto {
    #[default]
    Compact,
    Standard,
    Desktop,
}

impl From<ResourceProfileDto> for ResourceProfile {
    fn from(profile: ResourceProfileDto) -> Self {
        match profile {
            ResourceProfileDto::Compact => Self::Compact,
            ResourceProfileDto::Standard => Self::Standard,
            ResourceProfileDto::Desktop => Self::Desktop,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ClientOptionsDto {
    pub db_path: String,
    pub proxy_url: Option<String>,
    pub device_preset: String,
    pub preserve_deleted_messages: bool,
    pub resource_profile: ResourceProfileDto,
    pub connect_timeout_secs: Option<u32>,
    pub request_timeout_secs: Option<u32>,
    pub max_reconnect_attempts: Option<u32>,
}

#[derive(Debug, Clone, uniffi::Enum)]
pub enum AuthStateDto {
    ReadyForPhone,
    CodeSent {
        code_length: i32,
        hint_duration_ms: i64,
    },
    NeedsPassword {
        hint: Option<String>,
        email: Option<String>,
    },
    NeedsRegistration,
    LoggedIn {
        user_id: i64,
        display_name: String,
    },
}

#[derive(Debug, Clone, uniffi::Enum)]
pub enum ConnectionStateDto {
    Connecting,
    Connected,
    Reconnecting { delay_ms: u64, reason: String },
    Disconnected,
}

impl From<ConnectionState> for ConnectionStateDto {
    fn from(state: ConnectionState) -> Self {
        match state {
            ConnectionState::Connecting => Self::Connecting,
            ConnectionState::Connected => Self::Connected,
            ConnectionState::Reconnecting { delay, reason } => Self::Reconnecting {
                delay_ms: delay.as_millis() as u64,
                reason,
            },
            ConnectionState::Disconnected => Self::Disconnected,
        }
    }
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FolderDto {
    pub id: String,
    pub title: String,
    pub emoji: Option<String>,
    pub unread_count: i32,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct ReactionCounterDto {
    pub emoji: String,
    pub count: i32,
    pub is_mine: bool,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct AttachmentDto {
    pub attach_type: String,
    pub badge: String,
    pub url: Option<String>,
    pub sticker_image_candidates: Vec<String>,
    pub sticker_base_url: Option<String>,
    pub file_id: Option<i64>,
    pub video_id: Option<i64>,
    pub audio_id: Option<i64>,
    pub token: Option<String>,
    pub name: Option<String>,
    pub size: Option<i64>,
    pub width: Option<i32>,
    pub height: Option<i32>,
    pub duration_ms: Option<i64>,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct MessageDto {
    pub id: i64,
    pub chat_id: i64,
    pub sender_id: i64,
    pub sender_name: String,
    pub is_outgoing: bool,
    pub time_ms: i64,
    pub update_time_ms: Option<i64>,
    pub text: String,
    pub decrypted_text: Option<String>,
    pub is_e2ee: bool,
    pub is_edited: bool,
    pub edit_count: i32,
    pub deleted_remotely_at: Option<i64>,
    pub send_status: String,
    pub is_read: bool,
    pub reply_to_id: Option<i64>,
    pub reply_sender_name: Option<String>,
    pub reply_preview: Option<String>,
    pub forward_from_name: Option<String>,
    pub attaches: Vec<AttachmentDto>,
    pub reactions: Vec<ReactionCounterDto>,
    pub raw_json: String,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct ChatDto {
    pub id: i64,
    pub chat_type: String,
    pub title: String,
    pub subtitle: String,
    pub avatar_url: Option<String>,
    pub last_message_preview: String,
    pub last_message_sender: Option<String>,
    pub last_message_time_ms: i64,
    pub last_message_outgoing: bool,
    pub last_message_read: bool,
    pub unread_count: i32,
    pub is_muted: bool,
    pub is_online: bool,
    pub is_saved_messages: bool,
    pub is_service: bool,
    pub typing_label: Option<String>,
    pub partner_id: Option<i64>,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct EditHistoryEntryDto {
    pub id: i64,
    pub chat_id: i64,
    pub message_id: i64,
    pub old_text: String,
    pub new_text: String,
    pub edited_at_ms: i64,
}

impl From<MessageEditEntry> for EditHistoryEntryDto {
    fn from(e: MessageEditEntry) -> Self {
        Self {
            id: e.id,
            chat_id: e.chat_id,
            message_id: e.message_id,
            old_text: e.old_text,
            new_text: e.new_text,
            edited_at_ms: e.edited_at,
        }
    }
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FtsSearchHitDto {
    pub chat_id: i64,
    pub chat_title: String,
    pub message_id: i64,
    pub sender_id: i64,
    pub sender_name: String,
    pub time_ms: i64,
    pub text: String,
    pub snippet: String,
    pub deleted_remotely_at: Option<i64>,
}

impl FtsSearchHitDto {
    pub fn from_hit(hit: FtsSearchHit, cache: &ClientCache) -> Self {
        Self {
            chat_id: hit.chat_id,
            chat_title: cache.chat_title(hit.chat_id),
            message_id: hit.message_id,
            sender_id: hit.sender,
            sender_name: cache.sender_label(hit.sender),
            time_ms: hit.time,
            text: hit.text,
            snippet: hit.snippet,
            deleted_remotely_at: hit.deleted_remotely_at,
        }
    }
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct IntegrityInfoDto {
    pub version: String,
    pub abi: String,
    pub sig_hash_hex: String,
    pub dex_meta_hex: String,
    pub so_meta_hex: String,
}

impl IntegrityInfoDto {
    pub fn from_baseline(version: String, abi: String, b: &IntegrityBaseline) -> Self {
        Self {
            version,
            abi,
            sig_hash_hex: hex_encode(&b.sig_hash),
            dex_meta_hex: hex_encode(&b.dex_meta),
            so_meta_hex: hex_encode(&b.so_meta),
        }
    }
}

#[derive(Debug, Clone, uniffi::Enum)]
pub enum UpdateEventDto {
    ConnectionChanged { state: ConnectionStateDto },
    LoggedIn { user_id: i64, display_name: String },
    NewMessage {
        chat_id: i64,
        message: MessageDto,
        is_silent: bool,
    },
    MessageEdited { chat_id: i64, message: MessageDto },
    MessagesDeleted {
        chat_id: i64,
        message_ids: Vec<i64>,
        preserved: bool,
    },
    Typing {
        chat_id: i64,
        user_id: i64,
        label: Option<String>,
    },
    ChatUpdated { chat_id: i64 },
    ReadMark {
        chat_id: i64,
        user_id: i64,
        mark_ms: i64,
        unread_count: i32,
    },
    ReactionsChanged { chat_id: i64, message_id: i64 },
    FoldersUpdated,
    PresenceUpdated { user_id: i64, is_online: bool },
    SessionExpired,
    Error { message: String },
}

pub fn parse_device_preset(raw: &str) -> DevicePreset {
    match raw.trim().to_ascii_lowercase().as_str() {
        "samsung" | "samsung_s24" | "s24" => DevicePreset::SamsungS24,
        "xiaomi" | "xiaomi14" | "xiaomi_14" => DevicePreset::Xiaomi14,
        "oneplus" | "oneplus12" | "oneplus_12" => DevicePreset::OnePlus12,
        _ => DevicePreset::Pixel8,
    }
}

pub fn map_attachment(a: &MessageAttach) -> AttachmentDto {
    let url = a
        .base_url
        .as_deref()
        .or(a.url.as_deref())
        .or(a.photo_url.as_deref())
        .map(ToOwned::to_owned);
    AttachmentDto {
        attach_type: a.attach_type.clone(),
        badge: a.badge(),
        url,
        // Keep the advertised URLs separate so Android can choose a static preview
        // even when another field refers to an animation.
        sticker_image_candidates: if a.attach_type == "STICKER" {
            a.url
                .iter()
                .chain(a.photo_url.iter())
                .cloned()
                .collect()
        } else {
            Vec::new()
        },
        sticker_base_url: if a.attach_type == "STICKER" {
            a.base_url.clone()
        } else {
            None
        },
        file_id: a.file_id,
        video_id: a.video_id,
        audio_id: a.audio_id,
        token: a.token.clone(),
        name: a.name.clone(),
        size: a.size,
        width: a.width,
        height: a.height,
        duration_ms: a.duration,
    }
}

pub fn map_message(cache: &ClientCache, chat_id: i64, cm: &CachedMessage) -> MessageDto {
    let msg = &cm.msg;
    let is_outgoing = cm.is_outgoing(cache.my_id);
    let sender_name = cache.sender_label(msg.sender);
    let send_status = match &cm.status {
        SendStatus::Pending => "pending".to_owned(),
        SendStatus::Sent => "sent".to_owned(),
        SendStatus::Failed(_) => "failed".to_owned(),
    };
    let is_read = cache.is_message_read(chat_id, cm);

    let (reply_to_id, reply_sender_name, reply_preview, forward_from_name) =
        if let Some(link) = &msg.link {
            if link.link_type == "FORWARD" {
                let fname = link
                    .message
                    .as_ref()
                    .map(|m| cache.sender_label(m.sender))
                    .or_else(|| Some("Пересланное сообщение".to_owned()));
                (None, None, None, fname)
            } else {
                let rid = link
                    .message_id
                    .or_else(|| link.message.as_ref().map(|m| m.id));
                let r_sender = link
                    .message
                    .as_ref()
                    .map(|m| cache.sender_label(m.sender));
                let r_preview = link.message.as_ref().map(|m| m.preview());
                (rid, r_sender, r_preview, None)
            }
        } else {
            (None, None, None, None)
        };

    let reactions = msg
        .reaction_info
        .as_ref()
        .map(|info| {
            let my_id = info.your_reaction.as_ref().map(|r| r.id.as_str());
            info.counters
                .iter()
                .map(|c| ReactionCounterDto {
                    emoji: c.reaction.id.clone(),
                    count: c.count,
                    is_mine: my_id == Some(c.reaction.id.as_str()),
                })
                .collect()
        })
        .unwrap_or_default();

    let is_e2ee = msg.text.starts_with("MAXE2EE1:") || msg.text.starts_with("MAXE2EE2:");
    let raw_json = serde_json::to_string_pretty(msg).unwrap_or_default();

    MessageDto {
        id: msg.id,
        chat_id,
        sender_id: msg.sender,
        sender_name,
        is_outgoing,
        time_ms: msg.time,
        update_time_ms: msg.update_time,
        text: msg.text.clone(),
        decrypted_text: cm.decrypted_text.clone(),
        is_e2ee,
        is_edited: msg.is_edited() || cm.edit_count > 0,
        edit_count: cm.edit_count,
        deleted_remotely_at: cm.deleted_remotely_at,
        send_status,
        is_read,
        reply_to_id,
        reply_sender_name,
        reply_preview,
        forward_from_name,
        attaches: msg.attaches.iter().map(map_attachment).collect(),
        reactions,
        raw_json,
    }
}

pub fn map_raw_message(cache: &ClientCache, chat_id: i64, msg: &Message) -> MessageDto {
    let cm = cache
        .messages
        .get(&chat_id)
        .and_then(|list| list.iter().find(|m| m.msg.id == msg.id))
        .cloned()
        .unwrap_or_else(|| CachedMessage::sent(msg.clone()));
    map_message(cache, chat_id, &cm)
}

pub fn is_chat_muted(chat: &Chat) -> bool {
    if let Some(val) = chat.options.get("dontDisturbUntil") {
        if let Some(ts) = val.as_i64() {
            if ts > 0 || ts == -1 {
                return true;
            }
        }
        if let Some(s) = val.as_str() {
            if let Ok(ts) = s.parse::<i64>() {
                if ts > 0 || ts == -1 {
                    return true;
                }
            }
        }
    }
    chat.options
        .get("muted")
        .and_then(rmpv::Value::as_bool)
        .unwrap_or(false)
}

pub fn resolve_chat_avatar(cache: &ClientCache, chat: &Chat) -> Option<String> {
    if let Some(url) = chat
        .options
        .get("baseIconUrl")
        .or_else(|| chat.options.get("iconUrl"))
        .and_then(rmpv::Value::as_str)
        .filter(|s| !s.is_empty())
    {
        return Some(url.to_owned());
    }
    if let Some(partner_id) = chat.dialog_partner_id(cache.my_id) {
        if let Some(contact) = cache.contacts.get(&partner_id) {
            return contact
                .base_url
                .as_deref()
                .or(contact.base_raw_url.as_deref())
                .filter(|s| !s.is_empty())
                .map(ToOwned::to_owned);
        }
    }
    None
}

pub fn map_chat(cache: &ClientCache, chat: &Chat, now_ms: i64, now_inst: Instant) -> ChatDto {
    let partner_id = chat.dialog_partner_id(cache.my_id);
    let is_online = partner_id
        .and_then(|pid| cache.presence.get(&pid))
        .map(|p| p.is_online(now_ms))
        .unwrap_or(false);

    let last_msg = chat.last_message.as_ref();
    let last_message_preview = last_msg.map(Message::preview).unwrap_or_default();
    let last_message_sender = last_msg.and_then(|m| {
        if chat.chat_type == "CHAT" || m.sender == cache.my_id {
            Some(cache.sender_label(m.sender))
        } else {
            None
        }
    });
    let last_message_time_ms = chat.sort_timestamp();
    let last_message_outgoing = last_msg
        .map(|m| cache.my_id != 0 && m.sender == cache.my_id)
        .unwrap_or(false);
    let last_message_read = last_msg
        .map(|m| cache.is_message_read(chat.id, &CachedMessage::sent(m.clone())))
        .unwrap_or(false);

    ChatDto {
        id: chat.id,
        chat_type: chat.chat_type.clone(),
        title: cache.chat_title(chat.id),
        subtitle: cache.chat_subtitle(chat.id),
        avatar_url: resolve_chat_avatar(cache, chat),
        last_message_preview,
        last_message_sender,
        last_message_time_ms,
        last_message_outgoing,
        last_message_read,
        unread_count: chat.new_messages,
        is_muted: is_chat_muted(chat),
        is_online,
        is_saved_messages: chat.is_saved_messages(cache.my_id),
        is_service: chat.is_service_chat(),
        typing_label: cache.typing_label(chat.id, now_inst),
        partner_id,
    }
}

pub fn chat_matches_folder(cache: &ClientCache, chat: &Chat, folder: &Folder) -> bool {
    if folder.exclude.contains(&chat.id) {
        return false;
    }
    if folder.include.contains(&chat.id) {
        return true;
    }
    if folder.filters.is_empty() {
        return false;
    }
    let filters = folder.parsed_filters();
    let type_filters: Vec<FolderFilter> = filters
        .iter()
        .copied()
        .filter(|f| {
            matches!(
                f,
                FolderFilter::Dialog
                    | FolderFilter::Chat
                    | FolderFilter::Channel
                    | FolderFilter::Bot
            )
        })
        .collect();

    if !type_filters.is_empty() {
        let type_ok = type_filters.iter().any(|f| match f {
            FolderFilter::Dialog => chat.chat_type == "DIALOG",
            FolderFilter::Chat => chat.chat_type == "CHAT",
            FolderFilter::Channel => chat.chat_type == "CHANNEL",
            FolderFilter::Bot => chat
                .dialog_partner_id(cache.my_id)
                .and_then(|pid| cache.contacts.get(&pid))
                .map(|c| c.is_bot())
                .unwrap_or(false),
            _ => false,
        });
        if !type_ok {
            return false;
        }
    }

    for f in filters {
        match f {
            FolderFilter::Unread if chat.new_messages <= 0 => return false,
            FolderFilter::Read if chat.new_messages > 0 => return false,
            FolderFilter::Muted if !is_chat_muted(chat) => return false,
            FolderFilter::NotMuted if is_chat_muted(chat) => return false,
            FolderFilter::Owner if chat.owner != Some(cache.my_id) => return false,
            _ => {}
        }
    }
    true
}

pub fn map_folder(cache: &ClientCache, folder: &Folder) -> FolderDto {
    let unread_count = cache
        .chats
        .values()
        .filter(|c| c.status.as_deref() != Some("REMOVED"))
        .filter(|c| chat_matches_folder(cache, c, folder))
        .filter(|c| c.new_messages > 0)
        .count() as i32;
    FolderDto {
        id: folder.id.clone(),
        title: folder.title.clone(),
        emoji: folder.emoji.clone(),
        unread_count,
    }
}

pub fn now_millis() -> i64 {
    SystemClock.now_millis()
}

pub fn hex_encode(bytes: &[u8]) -> String {
    let mut s = String::with_capacity(bytes.len() * 2);
    for b in bytes {
        use std::fmt::Write;
        let _ = write!(&mut s, "{b:02x}");
    }
    s
}

#[cfg(test)]
mod sticker_mapping_tests {
    use super::{map_attachment, MessageAttach};
    use serde_json::json;

    #[test]
    fn sticker_keeps_advertised_static_preview_alongside_animation() {
        let attachment: MessageAttach = serde_json::from_value(json!({
            "_type": "STICKER",
            "url": "https://media.example.test/sticker.tgs",
            "baseUrl": "https://media.example.test/sticker-pack/",
            "photoUrl": "https://media.example.test/preview.webp",
        }))
        .expect("valid SDK attachment fixture");
        let mapped = map_attachment(&attachment);
        assert_eq!(
            mapped.sticker_base_url.as_deref(),
            Some("https://media.example.test/sticker-pack/"),
        );
        assert_eq!(
            mapped.sticker_image_candidates,
            vec![
                "https://media.example.test/sticker.tgs".to_owned(),
                "https://media.example.test/preview.webp".to_owned(),
            ]
        );
    }

    #[test]
    fn sticker_id_does_not_fabricate_an_image_address() {
        let attachment: MessageAttach =
            serde_json::from_value(json!({ "_type": "STICKER", "stickerId": 123 }))
                .expect("valid SDK attachment fixture");
        assert!(map_attachment(&attachment).sticker_image_candidates.is_empty());
    }
}

#[cfg(test)]
mod sdk_02_mapping_tests {
    use super::{ClientError, FfiError, ResourceProfile, ResourceProfileDto};
    use max_proto::Opcode;
    use std::time::Duration;

    #[test]
    fn resource_profile_maps_to_expected_sdk_variants() {
        assert!(matches!(
            ResourceProfile::from(ResourceProfileDto::Compact),
            ResourceProfile::Compact
        ));
        assert!(matches!(
            ResourceProfile::from(ResourceProfileDto::Standard),
            ResourceProfile::Standard
        ));
        assert!(matches!(
            ResourceProfile::from(ResourceProfileDto::Desktop),
            ResourceProfile::Desktop
        ));
    }

    #[test]
    fn client_errors_map_without_leaking_unexpected_variants() {
        assert!(matches!(
            FfiError::from(ClientError::Overloaded),
            FfiError::Overloaded { .. }
        ));
        assert!(matches!(
            FfiError::from(ClientError::Timeout {
                opcode: Opcode::Ping,
                duration: Duration::from_secs(20),
            }),
            FfiError::Network { .. }
        ));
        assert!(matches!(
            FfiError::from(ClientError::MalformedResponse {
                opcode: Opcode::MsgSend,
            }),
            FfiError::Network { detail } if detail.contains("MSG_SEND") || detail.contains("MsgSend") || detail.contains("19") || !detail.is_empty()
        ));
        assert!(matches!(
            FfiError::from(ClientError::Disconnected),
            FfiError::NotConnected { .. }
        ));
    }
}
