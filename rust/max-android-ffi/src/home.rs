use max_proto::payload::Folder;
use rmpv::Value;
use serde::Serialize;
use std::collections::BTreeMap;

#[derive(Serialize)]
pub struct NotificationChange {
    settings: ChatSettings,
}

#[derive(Serialize)]
struct ChatSettings {
    chats: BTreeMap<i64, QuietUntil>,
}

#[derive(Serialize)]
struct QuietUntil {
    #[serde(rename = "dontDisturbUntil")]
    until: i64,
}

pub fn notification_change(id: i64, until: i64) -> NotificationChange {
    NotificationChange {
        settings: ChatSettings {
            chats: BTreeMap::from([(id, QuietUntil { until })]),
        },
    }
}

fn field<'a>(value: &'a Value, name: &str) -> Option<&'a Value> {
    value
        .as_map()?
        .iter()
        .find(|(k, _)| k.as_str() == Some(name))
        .map(|(_, v)| v)
}

pub fn mute_settings(config: &Value) -> BTreeMap<i64, i64> {
    field(config, "chats")
        .and_then(Value::as_map)
        .into_iter()
        .flatten()
        .filter_map(|(id, settings)| {
            let id = id.as_i64().or_else(|| id.as_str()?.parse().ok())?;
            let until = field(settings, "dontDisturbUntil")?.as_i64()?;
            Some((id, until))
        })
        .collect()
}

// The SDK skips an empty favorites array. MAX needs an explicit [] to remove the last pin.
#[derive(Serialize)]
pub struct FolderChange<'a> {
    id: &'a str,
    title: &'a str,
    include: &'a [i64],
    exclude: &'a [i64],
    filters: &'a [i32],
    options: &'a [i32],
    favorites: Vec<i64>,
    #[serde(skip_serializing_if = "Option::is_none")]
    emoji: Option<&'a str>,
}

pub fn pin_change<'a>(folder: &'a Folder, ids: &[i64], pinned: bool) -> FolderChange<'a> {
    let mut favorites = folder.favorites.clone();
    if pinned {
        for id in ids {
            if !favorites.contains(id) {
                favorites.push(*id);
            }
        }
    } else {
        favorites.retain(|id| !ids.contains(id));
    }
    FolderChange {
        id: &folder.id,
        title: &folder.title,
        include: &folder.include,
        exclude: &folder.exclude,
        filters: &folder.filters,
        options: &folder.options,
        favorites,
        emoji: folder.emoji.as_deref(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn pins_preserve_other_fields_and_send_empty_array() {
        let folder = Folder {
            favorites: vec![42],
            options: vec![3],
            exclude: vec![9],
            ..Default::default()
        };
        let request = pin_change(&folder, &[42, 7, 7], true);
        assert_eq!(request.favorites, [42, 7]);
        let payload = serde_json::to_value(pin_change(&folder, &[42], false)).unwrap();
        assert_eq!(payload["favorites"], serde_json::json!([]));
        assert_eq!(payload["options"], serde_json::json!([3]));
        assert_eq!(payload["exclude"], serde_json::json!([9]));
    }

    #[test]
    fn config_accepts_numeric_and_text_chat_ids() {
        let wire = rmp_serde::to_vec_named(&notification_change(-8, -1)).unwrap();
        let data: Value = rmp_serde::from_slice(&wire).unwrap();
        let settings = field(&data, "settings").unwrap();
        assert_eq!(mute_settings(settings).get(&-8), Some(&-1));
        let config = Value::Map(vec![(
            "chats".into(),
            Value::Map(vec![(
                "123".into(),
                Value::Map(vec![("dontDisturbUntil".into(), 0.into())]),
            )]),
        )]);
        assert_eq!(mute_settings(&config).get(&123), Some(&0));
    }
}
