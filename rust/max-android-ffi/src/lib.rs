pub mod bridge;
pub mod dto;
mod home;

uniffi::setup_scaffolding!();

pub use bridge::{create_bridge, init_android_logging, MaxAndroidBridge, MaxEventListener};
pub use dto::*;
