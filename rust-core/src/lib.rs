pub mod adblock;
pub mod extension_engine;
pub mod omnibox;

#[cfg(target_os = "android")]
mod jni_bridge {
    use crate::adblock::should_block_request;
    use crate::extension_engine::{
        build_injection_bundle, install_extension_bytes, list_installed_extensions,
        remove_extension, set_extension_enabled,
    };
    use crate::omnibox::resolve_omnibox_input;
    use jni::objects::{JByteArray, JClass, JString};
    use jni::sys::{jboolean, jstring, JNI_FALSE, JNI_TRUE};
    use jni::JNIEnv;
    use std::path::Path;

    fn get_str(env: &mut JNIEnv, s: &JString) -> String {
        env.get_string(s)
            .map(|js| js.to_string_lossy().into_owned())
            .unwrap_or_default()
    }

    fn ret_str(env: &mut JNIEnv, val: String) -> jstring {
        env.new_string(val)
            .map(|s| s.into_raw())
            .unwrap_or(std::ptr::null_mut())
    }

    #[no_mangle]
    pub extern "system" fn Java_com_parrot_browser_RustCore_resolveInput(
        mut env: JNIEnv,
        _class: JClass,
        raw_input: JString,
        engine: JString,
    ) -> jstring {
        let input = get_str(&mut env, &raw_input);
        let eng = get_str(&mut env, &engine);
        ret_str(&mut env, resolve_omnibox_input(&input, &eng))
    }

    #[no_mangle]
    pub extern "system" fn Java_com_parrot_browser_RustCore_shouldBlockUrl(
        mut env: JNIEnv,
        _class: JClass,
        url: JString,
    ) -> jboolean {
        let u = get_str(&mut env, &url);
        if should_block_request(&u) {
            JNI_TRUE
        } else {
            JNI_FALSE
        }
    }

    #[no_mangle]
    pub extern "system" fn Java_com_parrot_browser_RustCore_installExtension(
        mut env: JNIEnv,
        _class: JClass,
        base_dir: JString,
        archive_bytes: JByteArray,
    ) -> jstring {
        let dir = get_str(&mut env, &base_dir);
        let bytes = env.convert_byte_array(archive_bytes).unwrap_or_default();
        let resp = match install_extension_bytes(Path::new(&dir), &bytes) {
            Ok(ext) => serde_json::json!({ "ok": true, "extension": ext }),
            Err(err) => serde_json::json!({ "ok": false, "error": err }),
        };
        ret_str(&mut env, resp.to_string())
    }

    #[no_mangle]
    pub extern "system" fn Java_com_parrot_browser_RustCore_listExtensions(
        mut env: JNIEnv,
        _class: JClass,
        base_dir: JString,
    ) -> jstring {
        let dir = get_str(&mut env, &base_dir);
        let list = list_installed_extensions(Path::new(&dir));
        let out = serde_json::to_string(&list).unwrap_or_else(|_| "[]".to_string());
        ret_str(&mut env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_parrot_browser_RustCore_setExtensionEnabled(
        mut env: JNIEnv,
        _class: JClass,
        base_dir: JString,
        ext_id: JString,
        enabled: jboolean,
    ) -> jboolean {
        let dir = get_str(&mut env, &base_dir);
        let id = get_str(&mut env, &ext_id);
        if set_extension_enabled(Path::new(&dir), &id, enabled == JNI_TRUE) {
            JNI_TRUE
        } else {
            JNI_FALSE
        }
    }

    #[no_mangle]
    pub extern "system" fn Java_com_parrot_browser_RustCore_removeExtension(
        mut env: JNIEnv,
        _class: JClass,
        base_dir: JString,
        ext_id: JString,
    ) -> jboolean {
        let dir = get_str(&mut env, &base_dir);
        let id = get_str(&mut env, &ext_id);
        if remove_extension(Path::new(&dir), &id) {
            JNI_TRUE
        } else {
            JNI_FALSE
        }
    }

    #[no_mangle]
    pub extern "system" fn Java_com_parrot_browser_RustCore_getScriptsForUrl(
        mut env: JNIEnv,
        _class: JClass,
        base_dir: JString,
        url: JString,
        run_at: JString,
    ) -> jstring {
        let dir = get_str(&mut env, &base_dir);
        let u = get_str(&mut env, &url);
        let phase = get_str(&mut env, &run_at);
        let bundle = build_injection_bundle(Path::new(&dir), &u, &phase);
        let out = serde_json::to_string(&bundle).unwrap_or_else(|_| "{}".to_string());
        ret_str(&mut env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_parrot_browser_RustCore_getExtensionPolyfill(
        mut env: JNIEnv,
        _class: JClass,
        ext_id: JString,
    ) -> jstring {
        let id = get_str(&mut env, &ext_id);
        let js = crate::extension_engine::public_polyfill_js(&id);
        ret_str(&mut env, js)
    }
}
