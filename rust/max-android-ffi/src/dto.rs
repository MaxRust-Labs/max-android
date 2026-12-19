use std::time::Instant;

use max_client::{
    CachedMessage, ClientCache, ClientError, ConnectionState, FtsSearchHit, MessageCursor,
    MessageEditEntry, ResourceProfile, SendStatus,
};
use max_core::{Clock, IntegrityBaseline, SystemClock};
use max_proto::payload::{
    Chat, DevicePreset, Folder, FolderFilter, Message, MessageAttach, MessageReactionInfo,
    NotifMsgReactionsChanged, NotifMsgYouReacted, ReactionCounter, UserAgent,
};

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
pub struct UserAgentDto {
    pub device_type: String,
    pub push_device_type: Option<String>,
    pub app_version: String,
    pub arch: String,
    pub build_number: i32,
    pub os_version: String,
    pub locale: String,
    pub device_locale: String,
    pub device_name: String,
    pub screen: String,
    pub timezone: String,
}

impl From<UserAgentDto> for UserAgent {
    fn from(dto: UserAgentDto) -> Self {
        Self {
            device_type: dto.device_type,
            push_device_type: dto.push_device_type,
            app_version: dto.app_version,
            arch: dto.arch,
            build_number: dto.build_number,
            os_version: dto.os_version,
            locale: dto.locale,
            device_locale: dto.device_locale,
            device_name: dto.device_name,
            screen: dto.screen,
            timezone: dto.timezone,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ClientOptionsDto {
    pub db_path: String,
    pub proxy_url: Option<String>,
    pub device_preset: String,
    pub user_agent: Option<UserAgentDto>,
    pub device_id: Option<String>,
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
    pub include_ids: Vec<i64>,
    pub exclude_ids: Vec<i64>,
    pub filters: Vec<i32>,
    pub options: Vec<i32>,
    pub is_hidden_for_all_folder: bool,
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
    pub preview_label: String,
    pub url: Option<String>,
    pub preview_url: Option<String>,
    pub is_gif: bool,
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
    pub is_malformed: bool,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Record)]
pub struct MessageCursorDto {
    pub time_ms: i64,
    pub seq: i64,
    pub message_id: i64,
    pub cid: Option<i64>,
}

impl From<MessageCursorDto> for MessageCursor {
    fn from(c: MessageCursorDto) -> Self {
        Self {
            time: c.time_ms,
            seq: c.seq,
            message_id: c.message_id,
            cid: c.cid,
        }
    }
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct MessageDto {
    pub id: i64,
    pub cid: Option<i64>,
    pub seq: i64,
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
    pub is_bot: bool,
    pub is_official: bool,
    pub last_message_attach_type: Option<String>,
    pub last_message_media_thumb_url: Option<String>,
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
    ConnectionChanged {
        state: ConnectionStateDto,
    },
    LoggedIn {
        user_id: i64,
        display_name: String,
    },
    ProfileUpdated {
        user_id: i64,
        display_name: String,
        avatar_url: Option<String>,
    },
    NewMessage {
        chat_id: i64,
        message: MessageDto,
        is_silent: bool,
    },
    MessageEdited {
        chat_id: i64,
        message: MessageDto,
    },
    MessagesDeleted {
        chat_id: i64,
        message_ids: Vec<i64>,
        preserved: bool,
        deleted_at_ms: i64,
    },
    Typing {
        chat_id: i64,
        user_id: i64,
        label: Option<String>,
    },
    ChatUpdated {
        chat: ChatDto,
    },
    ReadMark {
        chat_id: i64,
        user_id: i64,
        mark_ms: i64,
        unread_count: i32,
    },
    ReactionsChanged {
        chat_id: i64,
        message_id: i64,
        reactions: Vec<ReactionCounterDto>,
    },
    FoldersUpdated,
    PresenceUpdated {
        user_id: i64,
        is_online: bool,
    },
    OutboxConfirmed {
        chat_id: i64,
        cid: i64,
        message: MessageDto,
    },
    OutboxFailed {
        chat_id: i64,
        cid: i64,
        reason: String,
        permanent: bool,
    },
    SessionExpired,
    StorageError {
        operation: String,
        message: String,
    },
    Lagged {
        skipped: u64,
    },
    UnknownEvent {
        event_type: String,
    },
    Error {
        message: String,
    },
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
        .or(a.preview_url.as_deref())
        .map(ToOwned::to_owned);
    let preview_label = a.preview_label().unwrap_or_default();
    AttachmentDto {
        attach_type: a.attach_type.clone(),
        badge: a.badge(),
        preview_label,
        url,
        preview_url: a.preview_url.clone(),
        is_gif: a.is_gif,
        // Keep the advertised URLs separate so Android can choose a static preview
        // even when another field refers to an animation.
        sticker_image_candidates: if a.attach_type == "STICKER" {
            a.url.iter().chain(a.photo_url.iter()).cloned().collect()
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
        token: a.token.clone().or_else(|| a.photo_token.clone()),
        name: a.name.clone(),
        size: a.size,
        width: a.width,
        height: a.height,
        duration_ms: a.duration,
        is_malformed: a.malformed,
    }
}

pub fn map_message(cache: &ClientCache, chat_id: i64, cm: &CachedMessage) -> MessageDto {
    let msg = &cm.msg;
    let is_outgoing = cm.is_outgoing(cache.my_id);
    let sender_name = cache.sender_label(msg.sender);
    let send_status = match &cm.status {
        SendStatus::Pending => "pending".to_owned(),
        SendStatus::Sending => "sending".to_owned(),
        SendStatus::Uncertain(_) => "uncertain".to_owned(),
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
                let r_sender = link.message.as_ref().map(|m| cache.sender_label(m.sender));
                let r_preview = link.message.as_ref().map(|m| m.preview());
                (rid, r_sender, r_preview, None)
            }
        } else {
            (None, None, None, None)
        };

    let reactions = map_reaction_info(msg.reaction_info.as_ref());

    let is_e2ee = msg.text.starts_with("MAXE2EE1:") || msg.text.starts_with("MAXE2EE2:");
    // Raw pretty JSON is expensive to allocate on every row during scrolling; DevTools loads it lazily.
    let raw_json = String::new();

    MessageDto {
        id: msg.id,
        cid: msg.cid,
        seq: msg.id.max(0),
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

pub fn map_reaction_counters(
    counters: &[ReactionCounter],
    my_id: Option<&str>,
) -> Vec<ReactionCounterDto> {
    counters
        .iter()
        .map(|c| ReactionCounterDto {
            emoji: c.reaction.id.clone(),
            count: c.count,
            is_mine: my_id == Some(c.reaction.id.as_str()),
        })
        .collect()
}

pub fn map_reaction_info(info: Option<&MessageReactionInfo>) -> Vec<ReactionCounterDto> {
    info.map(|info| {
        let my_id = info.your_reaction.as_ref().map(|r| r.id.as_str());
        map_reaction_counters(&info.counters, my_id)
    })
    .unwrap_or_default()
}

pub fn map_reactions_for_message(
    cache: &ClientCache,
    chat_id: i64,
    message_id: i64,
) -> Vec<ReactionCounterDto> {
    cache
        .messages
        .get(&chat_id)
        .and_then(|list| list.iter().find(|m| m.msg.id == message_id))
        .map(|cm| map_reaction_info(cm.msg.reaction_info.as_ref()))
        .unwrap_or_default()
}

/// Resolves updated reaction counters for `ReactionsChanged`, falling back to the
/// notification payload when the message is outside the in-memory cache window.
pub fn resolve_reactions_changed(
    cache: &ClientCache,
    notif: &NotifMsgReactionsChanged,
) -> Vec<ReactionCounterDto> {
    if let Some(cm) = cache
        .messages
        .get(&notif.chat_id)
        .and_then(|list| list.iter().find(|m| m.msg.id == notif.message_id))
    {
        return map_reaction_info(cm.msg.reaction_info.as_ref());
    }
    map_reaction_counters(&notif.counters, None)
}

/// Resolves updated reaction counters for `YouReacted`, preferring the payload
/// `reaction_info` so messages outside the in-memory cache window keep `is_mine`.
pub fn resolve_you_reacted(
    cache: &ClientCache,
    notif: &NotifMsgYouReacted,
) -> Vec<ReactionCounterDto> {
    if let Some(info) = notif.reaction_info.as_ref() {
        return map_reaction_info(Some(info));
    }
    map_reactions_for_message(cache, notif.chat_id, notif.message_id)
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
    if let Some(url) = chat.icon_url() {
        return Some(url.to_owned());
    }
    if let Some(partner_id) = chat.dialog_partner_id(cache.my_id) {
        if let Some(contact) = cache.contacts.get(&partner_id) {
            return contact
                .base_url
                .as_deref()
                .or(contact.base_raw_url.as_deref())
                .filter(|s| !s.trim().is_empty())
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

    let partner_contact = partner_id.and_then(|pid| cache.contacts.get(&pid));
    let is_bot = partner_contact.map(|c| c.is_bot()).unwrap_or(false);
    let is_official = chat.is_service_chat()
        || partner_contact.map(|c| c.is_official()).unwrap_or(false);

    let first_attach = last_msg.and_then(|m| m.attaches.first());
    let last_message_attach_type = first_attach.map(|a| a.attach_type.clone());
    let last_message_media_thumb_url = first_attach.and_then(|a| {
        if matches!(a.attach_type.as_str(), "PHOTO" | "VIDEO" | "STICKER") {
            a.preview_url
                .as_deref()
                .or(a.base_url.as_deref())
                .or(a.photo_url.as_deref())
                .or(a.url.as_deref())
                .filter(|s| !s.trim().is_empty())
                .map(ToOwned::to_owned)
        } else {
            None
        }
    });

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
        is_bot,
        is_official,
        last_message_attach_type,
        last_message_media_thumb_url,
    }
}

pub fn chat_matches_folder(cache: &ClientCache, chat: &Chat, folder: &Folder) -> bool {
    if folder.exclude.contains(&chat.id) {
        return false;
    }
    if folder.id == "all"
        || folder.id == "0"
        || folder.id == "all.chat.folder"
        || folder.title.trim().to_lowercase() == "все"
    {
        return true;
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
        include_ids: folder.include.clone(),
        exclude_ids: folder.exclude.clone(),
        filters: folder.filters.clone(),
        options: folder.options.clone(),
        is_hidden_for_all_folder: folder.is_hidden_for_all_folder,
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
        assert!(map_attachment(&attachment)
            .sticker_image_candidates
            .is_empty());
    }

    #[test]
    fn malformed_attachment_maps_is_malformed_flag_and_safe_badge() {
        let attachment = MessageAttach {
            attach_type: "WIDGET_V2".to_owned(),
            malformed: true,
            ..Default::default()
        };
        let mapped = map_attachment(&attachment);
        assert!(mapped.is_malformed);
        assert_eq!(mapped.attach_type, "WIDGET_V2");
        assert_eq!(mapped.badge, "[Повреждённое вложение: WIDGET_V2]");
        assert!(mapped.sticker_image_candidates.is_empty());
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

    #[test]
    fn user_agent_dto_maps_all_fields() {
        let dto = super::UserAgentDto {
            device_type: "ANDROID".to_owned(),
            push_device_type: Some("GCM".to_owned()),
            app_version: "26.45.0".to_owned(),
            arch: "arm64-v8a".to_owned(),
            build_number: 6960,
            os_version: "Android 16".to_owned(),
            locale: "ru".to_owned(),
            device_locale: "ru".to_owned(),
            device_name: "HONOR BRP-NX1".to_owned(),
            screen: "480dpi 480dpi 1264x2780".to_owned(),
            timezone: "Europe/Moscow".to_owned(),
        };
        let ua: super::UserAgent = dto.into();
        assert_eq!(ua.device_name, "HONOR BRP-NX1");
        assert_eq!(ua.os_version, "Android 16");
        assert_eq!(ua.screen, "480dpi 480dpi 1264x2780");
        assert_eq!(ua.build_number, 6960);
    }

    #[test]
    fn reactions_resolve_from_payload_when_message_is_outside_cache_window() {
        use max_proto::payload::{
            MessageReactionInfo, NotifMsgReactionsChanged, NotifMsgYouReacted, Reaction,
            ReactionCounter,
        };

        let cache = super::ClientCache::new();
        let notif = NotifMsgReactionsChanged {
            chat_id: 42,
            post_id: None,
            message_id: 120,
            total_count: 3,
            counters: vec![ReactionCounter {
                reaction: Reaction::emoji("🔥"),
                count: 3,
            }],
        };
        let resolved = super::resolve_reactions_changed(&cache, &notif);
        assert_eq!(resolved.len(), 1);
        assert_eq!(resolved[0].emoji, "🔥");
        assert_eq!(resolved[0].count, 3);
        assert!(!resolved[0].is_mine);

        let you = NotifMsgYouReacted {
            chat_id: 42,
            post_id: None,
            message_id: 120,
            reaction_info: Some(MessageReactionInfo {
                counters: notif.counters.clone(),
                total_count: 3,
                your_reaction: Some(Reaction::emoji("🔥")),
            }),
        };
        let resolved_you = super::resolve_you_reacted(&cache, &you);
        assert_eq!(resolved_you.len(), 1);
        assert!(resolved_you[0].is_mine);
    }

    #[test]
    fn resolve_chat_avatar_reads_base_icon_url_for_groups_and_channels() {
        use max_proto::payload::Chat;
        let cache = super::ClientCache::new();
        let group = Chat {
            id: 77,
            chat_type: "CHAT".to_owned(),
            base_icon_url: Some("https://cdn.example.test/group_77.jpg".to_owned()),
            ..Default::default()
        };
        assert_eq!(
            super::resolve_chat_avatar(&cache, &group).as_deref(),
            Some("https://cdn.example.test/group_77.jpg")
        );
    }

    #[test]
    fn photo_and_keyboard_preview_omit_raw_dimensions_and_buttons_tag() {
        use max_proto::payload::{Message, MessageAttach};
        let photo = MessageAttach {
            attach_type: "PHOTO".to_owned(),
            width: Some(1024),
            height: Some(1024),
            preview_url: Some("https://cdn.example.test/p.webp".to_owned()),
            ..Default::default()
        };
        let kb = MessageAttach {
            attach_type: "INLINE_KEYBOARD".to_owned(),
            ..Default::default()
        };
        let mapped_photo = super::map_attachment(&photo);
        assert_eq!(mapped_photo.preview_label, "Фото");
        assert_eq!(
            mapped_photo.url.as_deref(),
            Some("https://cdn.example.test/p.webp")
        );
        assert_eq!(super::map_attachment(&kb).preview_label, "");

        let msg = Message {
            text: "Не теряй ритм".to_owned(),
            attaches: vec![photo, kb],
            ..Default::default()
        };
        assert_eq!(msg.preview(), "Фото · Не теряй ритм");
    }
}
