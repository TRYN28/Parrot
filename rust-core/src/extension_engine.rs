use serde::{Deserialize, Serialize};
use std::fs;
use std::io::{Cursor, Read};
use std::path::{Path, PathBuf};
use zip::ZipArchive;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ContentScriptEntry {
    #[serde(default)]
    pub matches: Vec<String>,
    #[serde(default)]
    pub exclude_matches: Vec<String>,
    #[serde(default)]
    pub js: Vec<String>,
    #[serde(default)]
    pub css: Vec<String>,
    #[serde(default = "default_run_at")]
    pub run_at: String,
}

fn default_run_at() -> String {
    "document_idle".to_string()
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ActionInfo {
    pub default_popup: Option<String>,
    pub default_title: Option<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ExtensionManifest {
    pub name: String,
    #[serde(default = "default_version")]
    pub version: String,
    #[serde(default)]
    pub description: String,
    #[serde(default = "default_mv")]
    pub manifest_version: u32,
    #[serde(default)]
    pub permissions: Vec<String>,
    #[serde(default)]
    pub content_scripts: Vec<ContentScriptEntry>,
    pub action: Option<ActionInfo>,
    pub browser_action: Option<ActionInfo>,
}

fn default_version() -> String {
    "1.0".to_string()
}

fn default_mv() -> u32 {
    3
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct InstalledExtension {
    pub id: String,
    pub name: String,
    pub version: String,
    pub description: String,
    pub manifest_version: u32,
    pub enabled: bool,
    pub permissions: Vec<String>,
    pub content_script_count: usize,
    pub popup_path: Option<String>,
    pub root_dir: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
struct StoredMeta {
    pub id: String,
    pub enabled: bool,
    pub content_root: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct InjectionBundle {
    pub matched_extensions: Vec<String>,
    pub script: String,
}

/// Strips CRX2 or CRX3 header if present, returning the raw ZIP slice.
pub fn strip_crx_header(bytes: &[u8]) -> Result<&[u8], String> {
    if bytes.len() < 4 {
        return Err("Archivo demasiado pequeño.".to_string());
    }
    // Plain ZIP
    if &bytes[0..2] == b"PK" {
        return Ok(bytes);
    }
    // CRX magic "Cr24"
    if &bytes[0..4] == b"Cr24" {
        if bytes.len() < 12 {
            return Err("Cabecera CRX incompleta.".to_string());
        }
        let version = u32::from_le_bytes([bytes[4], bytes[5], bytes[6], bytes[7]]);
        if version == 3 {
            let header_len = u32::from_le_bytes([bytes[8], bytes[9], bytes[10], bytes[11]]) as usize;
            let zip_offset = 12usize.saturating_add(header_len);
            if zip_offset >= bytes.len() {
                return Err("Cabecera CRX3 inválida.".to_string());
            }
            return Ok(&bytes[zip_offset..]);
        } else if version == 2 {
            if bytes.len() < 16 {
                return Err("Cabecera CRX2 incompleta.".to_string());
            }
            let pub_len = u32::from_le_bytes([bytes[8], bytes[9], bytes[10], bytes[11]]) as usize;
            let sig_len = u32::from_le_bytes([bytes[12], bytes[13], bytes[14], bytes[15]]) as usize;
            let zip_offset = 16usize.saturating_add(pub_len).saturating_add(sig_len);
            if zip_offset >= bytes.len() {
                return Err("Cabecera CRX2 inválida.".to_string());
            }
            return Ok(&bytes[zip_offset..]);
        } else {
            return Err(format!("Versión CRX no soportada: {}", version));
        }
    }
    Err("Formato no reconocido (se requiere .crx o .zip).".to_string())
}

fn sanitize_id(name: &str) -> String {
    let mut out: String = name
        .to_lowercase()
        .chars()
        .map(|c| if c.is_ascii_alphanumeric() { c } else { '_' })
        .collect();
    while out.contains("__") {
        out = out.replace("__", "_");
    }
    let trimmed = out.trim_matches('_').to_string();
    if trimmed.is_empty() {
        "extension".to_string()
    } else {
        trimmed
    }
}

fn find_manifest_root(dir: &Path) -> Option<PathBuf> {
    if dir.join("manifest.json").is_file() {
        return Some(dir.to_path_buf());
    }
    if let Ok(entries) = fs::read_dir(dir) {
        for entry in entries.flatten() {
            let p = entry.path();
            if p.is_dir() && p.join("manifest.json").is_file() {
                return Some(p);
            }
        }
    }
    None
}

pub fn install_extension_bytes(
    base_dir: &Path,
    archive_bytes: &[u8],
) -> Result<InstalledExtension, String> {
    let zip_bytes = strip_crx_header(archive_bytes)?;
    let reader = Cursor::new(zip_bytes);
    let mut archive = ZipArchive::new(reader).map_err(|e| format!("Error ZIP: {}", e))?;

    fs::create_dir_all(base_dir).map_err(|e| format!("Error creando carpeta: {}", e))?;
    let temp_dir = base_dir.join(format!("_tmp_{}", std::process::id()));
    if temp_dir.exists() {
        let _ = fs::remove_dir_all(&temp_dir);
    }
    fs::create_dir_all(&temp_dir).map_err(|e| format!("Error temporal: {}", e))?;

    for i in 0..archive.len() {
        let mut file = archive.by_index(i).map_err(|e| format!("Error entrada ZIP: {}", e))?;
        let Some(rel_path) = file.enclosed_name().map(|p| p.to_path_buf()) else {
            continue;
        };
        let out_path = temp_dir.join(rel_path);
        if file.is_dir() {
            let _ = fs::create_dir_all(&out_path);
        } else {
            if let Some(parent) = out_path.parent() {
                let _ = fs::create_dir_all(parent);
            }
            let mut buf = Vec::new();
            file.read_to_end(&mut buf)
                .map_err(|e| format!("Error leyendo archivo ZIP: {}", e))?;
            fs::write(&out_path, &buf)
                .map_err(|e| format!("Error escribiendo archivo: {}", e))?;
        }
    }

    let Some(manifest_root) = find_manifest_root(&temp_dir) else {
        let _ = fs::remove_dir_all(&temp_dir);
        return Err("No se encontró manifest.json dentro de la extensión.".to_string());
    };

    let manifest_raw = fs::read_to_string(manifest_root.join("manifest.json"))
        .map_err(|e| format!("Error leyendo manifest.json: {}", e))?;
    let manifest: ExtensionManifest = serde_json::from_str(&manifest_raw)
        .map_err(|e| format!("manifest.json inválido: {}", e))?;

    let id = sanitize_id(&manifest.name);
    let final_dir = base_dir.join(&id);
    if final_dir.exists() {
        let _ = fs::remove_dir_all(&final_dir);
    }
    fs::rename(&temp_dir, &final_dir).map_err(|e| format!("Error instalando extensión: {}", e))?;

    let final_content_root = find_manifest_root(&final_dir).unwrap_or_else(|| final_dir.clone());
    let meta = StoredMeta {
        id: id.clone(),
        enabled: true,
        content_root: final_content_root.to_string_lossy().into_owned(),
    };
    let meta_json = serde_json::to_string_pretty(&meta).unwrap_or_default();
    let _ = fs::write(final_dir.join("parrot_meta.json"), meta_json);

    let popup = manifest
        .action
        .as_ref()
        .and_then(|a| a.default_popup.clone())
        .or_else(|| {
            manifest
                .browser_action
                .as_ref()
                .and_then(|a| a.default_popup.clone())
        });

    Ok(InstalledExtension {
        id,
        name: manifest.name,
        version: manifest.version,
        description: manifest.description,
        manifest_version: manifest.manifest_version,
        enabled: true,
        permissions: manifest.permissions,
        content_script_count: manifest.content_scripts.len(),
        popup_path: popup,
        root_dir: final_content_root.to_string_lossy().into_owned(),
    })
}

pub fn list_installed_extensions(base_dir: &Path) -> Vec<InstalledExtension> {
    let mut list = Vec::new();
    let Ok(entries) = fs::read_dir(base_dir) else {
        return list;
    };
    for entry in entries.flatten() {
        let dir = entry.path();
        if !dir.is_dir() {
            continue;
        }
        let meta_path = dir.join("parrot_meta.json");
        let meta: StoredMeta = match fs::read_to_string(&meta_path)
            .ok()
            .and_then(|s| serde_json::from_str(&s).ok())
        {
            Some(m) => m,
            None => continue,
        };
        let content_root = PathBuf::from(&meta.content_root);
        let manifest_raw = match fs::read_to_string(content_root.join("manifest.json")) {
            Ok(s) => s,
            Err(_) => continue,
        };
        let manifest: ExtensionManifest = match serde_json::from_str(&manifest_raw) {
            Ok(m) => m,
            Err(_) => continue,
        };
        let popup = manifest
            .action
            .as_ref()
            .and_then(|a| a.default_popup.clone())
            .or_else(|| {
                manifest
                    .browser_action
                    .as_ref()
                    .and_then(|a| a.default_popup.clone())
            });

        list.push(InstalledExtension {
            id: meta.id,
            name: manifest.name,
            version: manifest.version,
            description: manifest.description,
            manifest_version: manifest.manifest_version,
            enabled: meta.enabled,
            permissions: manifest.permissions,
            content_script_count: manifest.content_scripts.len(),
            popup_path: popup,
            root_dir: meta.content_root,
        });
    }
    list.sort_by(|a, b| a.name.to_lowercase().cmp(&b.name.to_lowercase()));
    list
}

pub fn set_extension_enabled(base_dir: &Path, id: &str, enabled: bool) -> bool {
    let meta_path = base_dir.join(id).join("parrot_meta.json");
    let Ok(raw) = fs::read_to_string(&meta_path) else {
        return false;
    };
    let Ok(mut meta) = serde_json::from_str::<StoredMeta>(&raw) else {
        return false;
    };
    meta.enabled = enabled;
    let Ok(out) = serde_json::to_string_pretty(&meta) else {
        return false;
    };
    fs::write(meta_path, out).is_ok()
}

pub fn remove_extension(base_dir: &Path, id: &str) -> bool {
    let target = base_dir.join(id);
    if target.exists() {
        fs::remove_dir_all(target).is_ok()
    } else {
        false
    }
}

pub fn matches_url_pattern(pattern: &str, url: &str) -> bool {
    let p = pattern.trim();
    if p == "<all_urls>" || p == "*://*/*" {
        return url.starts_with("http://") || url.starts_with("https://");
    }
    glob_match(p, url)
}

fn glob_match(pattern: &str, text: &str) -> bool {
    let p: Vec<char> = pattern.chars().collect();
    let t: Vec<char> = text.chars().collect();
    let (mut pi, mut ti) = (0usize, 0usize);
    let (mut star_pi, mut star_ti) = (None, 0usize);

    while ti < t.len() {
        if pi < p.len() && p[pi] == t[ti] {
            pi += 1;
            ti += 1;
        } else if pi < p.len() && p[pi] == '*' {
            star_pi = Some(pi);
            star_ti = ti;
            pi += 1;
        } else if let Some(sp) = star_pi {
            pi = sp + 1;
            star_ti += 1;
            ti = star_ti;
        } else {
            return false;
        }
    }
    while pi < p.len() && p[pi] == '*' {
        pi += 1;
    }
    pi == p.len()
}

pub fn public_polyfill_js(ext_id: &str) -> String {
    webextension_polyfill_js(ext_id)
}

fn webextension_polyfill_js(ext_id: &str) -> String {
    format!(
        r#"(function(){{
if(!window.__parrotExtInit){{
  window.__parrotExtInit=true;
  var listeners={{storage:[],runtime:[],tabs:[]}};
  var makeStorage=function(area){{
    return {{
      get:function(keys,cb){{
        var res={{}};
        try{{
          if(window.ParrotExtBridge){{
            var rawJson=window.ParrotExtBridge.storageGet({id:?},area,JSON.stringify(keys===undefined?null:keys));
            res=JSON.parse(rawJson||'{{}}');
          }}else{{
            var prefix='parrot_ext_'+area+'_';
            var list=Array.isArray(keys)?keys:(typeof keys==='string'?[keys]:Object.keys(keys||{{}}));
            list.forEach(function(k){{
              var raw=localStorage.getItem(prefix+k);
              if(raw!==null){{try{{res[k]=JSON.parse(raw);}}catch(e){{res[k]=raw;}}}}
              else if(keys&&typeof keys==='object'&&!Array.isArray(keys)&&k in keys){{res[k]=keys[k];}}
            }});
          }}
        }}catch(e){{}}
        if(cb)cb(res);
        return Promise.resolve(res);
      }},
      set:function(items,cb){{
        try{{
          if(window.ParrotExtBridge){{
            window.ParrotExtBridge.storageSet({id:?},area,JSON.stringify(items||{{}}));
          }}else{{
            var prefix='parrot_ext_'+area+'_';
            Object.keys(items||{{}}).forEach(function(k){{localStorage.setItem(prefix+k,JSON.stringify(items[k]));}});
          }}
          var changes={{}};
          Object.keys(items||{{}}).forEach(function(k){{changes[k]={{newValue:items[k]}};}});
          listeners.storage.forEach(function(fn){{try{{fn(changes,area);}}catch(e){{}}}});
        }}catch(e){{}}
        if(cb)cb();
        return Promise.resolve();
      }},
      remove:function(keys,cb){{
        try{{
          var arr=Array.isArray(keys)?keys:[keys];
          if(window.ParrotExtBridge){{
            window.ParrotExtBridge.storageRemove({id:?},area,JSON.stringify(arr));
          }}else{{
            var prefix='parrot_ext_'+area+'_';
            arr.forEach(function(k){{localStorage.removeItem(prefix+k);}});
          }}
        }}catch(e){{}}
        if(cb)cb();
        return Promise.resolve();
      }}
    }};
  }};
  window.chrome=window.chrome||{{}};
  window.chrome.runtime=window.chrome.runtime||{{
    id:{id:?},
    lastError:null,
    getURL:function(p){{return p;}},
    onInstalled:{{addListener:function(){{}}}},
    onStartup:{{addListener:function(){{}}}},
    onMessage:{{addListener:function(fn){{listeners.runtime.push(fn);}}}},
    sendMessage:function(msg,cb){{
      var p=new Promise(function(resolve){{
        try{{
          if(window.ParrotExtBridge){{
            var raw=window.ParrotExtBridge.sendRuntimeMessage({id:?},JSON.stringify(msg||{{}}));
            var parsed=JSON.parse(raw||'{{}}');
            if(cb)cb(parsed);
            resolve(parsed);
            return;
          }}
        }}catch(e){{}}
        if(cb)cb({{}});
        resolve({{}});
      }});
      return p;
    }},
    sendNativeMessage:function(host,msg,cb){{
      return new Promise(function(resolve,reject){{
        try{{
          if(window.ParrotExtBridge){{
            var raw=window.ParrotExtBridge.sendNativeMessage(String(host||''),JSON.stringify(msg||{{}}));
            var parsed=JSON.parse(raw||'{{}}');
            if(cb)cb(parsed);
            resolve(parsed);
            return;
          }}
        }}catch(e){{
          if(cb)cb({{ok:false,error:String(e)}});
          reject(e);
          return;
        }}
        var fallback={{ok:false,error:'Host nativo no disponible'}};
        if(cb)cb(fallback);
        resolve(fallback);
      }});
    }}
  }};
  window.chrome.storage=window.chrome.storage||{{
    local:makeStorage('local'),
    sync:makeStorage('sync'),
    onChanged:{{addListener:function(fn){{listeners.storage.push(fn);}}}}
  }};
  window.chrome.tabs=window.chrome.tabs||{{
    query:function(q,cb){{
      var tabs=[{{id:1,active:true,url:location.href,title:document.title}}];
      try{{
        if(window.ParrotExtBridge){{
          tabs=JSON.parse(window.ParrotExtBridge.queryActiveTab());
        }}
      }}catch(e){{}}
      if(cb)cb(tabs);
      return Promise.resolve(tabs);
    }},
    sendMessage:function(tabId,msg,cb){{
      try{{
        if(window.ParrotExtBridge){{
          window.ParrotExtBridge.sendTabMessage(JSON.stringify(msg||{{}}));
        }}
      }}catch(e){{}}
      if(cb)cb({{}});
      return Promise.resolve({{}});
    }},
    create:function(opts,cb){{
      if(opts&&opts.url&&window.ParrotExtBridge){{window.ParrotExtBridge.openTab(opts.url);}}
      if(cb)cb({{id:2}});
      return Promise.resolve({{id:2}});
    }}
  }};
  window.chrome.declarativeNetRequest=window.chrome.declarativeNetRequest||{{
    updateDynamicRules:function(o,cb){{if(cb)cb();return Promise.resolve();}},
    getDynamicRules:function(cb){{if(cb)cb([]);return Promise.resolve([]);}}
  }};
  window.chrome.alarms=window.chrome.alarms||{{
    create:function(){{}},
    onAlarm:{{addListener:function(){{}}}}
  }};
  window.chrome.commands=window.chrome.commands||{{onCommand:{{addListener:function(){{}}}}}};
  window.chrome.i18n=window.chrome.i18n||{{getMessage:function(k){{return k;}}}};
  window.browser=window.browser||window.chrome;
}}
}})();"#,
        id = ext_id
    )
}

pub fn build_injection_bundle(
    base_dir: &Path,
    url: &str,
    run_at_filter: &str,
) -> InjectionBundle {
    let extensions = list_installed_extensions(base_dir);
    let mut matched_extensions = Vec::new();
    let mut script = String::new();

    for ext in extensions {
        if !ext.enabled {
            continue;
        }
        let root = PathBuf::from(&ext.root_dir);
        let Ok(manifest_raw) = fs::read_to_string(root.join("manifest.json")) else {
            continue;
        };
        let Ok(manifest) = serde_json::from_str::<ExtensionManifest>(&manifest_raw) else {
            continue;
        };

        let mut ext_matched = false;
        for cs in &manifest.content_scripts {
            let phase_matches = if run_at_filter == "document_start" {
                cs.run_at == "document_start"
            } else {
                cs.run_at != "document_start"
            };
            if !phase_matches {
                continue;
            }
            if !cs.matches.iter().any(|m| matches_url_pattern(m, url)) {
                continue;
            }
            if cs.exclude_matches.iter().any(|m| matches_url_pattern(m, url)) {
                continue;
            }
            if !ext_matched {
                ext_matched = true;
                matched_extensions.push(ext.name.clone());
                script.push_str(&webextension_polyfill_js(&ext.id));
                script.push('\n');
            }
            for css_rel in &cs.css {
                if let Ok(css_code) = fs::read_to_string(root.join(css_rel)) {
                    let escaped = serde_json::to_string(&css_code).unwrap_or_else(|_| "\"\"".to_string());
                    script.push_str(&format!(
                        "(function(){{var s=document.createElement('style');s.textContent={};(document.head||document.documentElement).appendChild(s);}})();\n",
                        escaped
                    ));
                }
            }
            for js_rel in &cs.js {
                if let Ok(js_code) = fs::read_to_string(root.join(js_rel)) {
                    script.push_str(&format!("try{{\n(function(){{\n{}\n}})();\n}}catch(e){{console.warn('ParrotExt',e);}}\n", js_code));
                }
            }
        }
    }

    InjectionBundle {
        matched_extensions,
        script,
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::io::Write;

    #[test]
    fn strips_crx3_header_to_zip() {
        let mut fake_crx = Vec::new();
        fake_crx.extend_from_slice(b"Cr24");
        fake_crx.extend_from_slice(&3u32.to_le_bytes());
        fake_crx.extend_from_slice(&4u32.to_le_bytes());
        fake_crx.extend_from_slice(&[1, 2, 3, 4]);
        fake_crx.extend_from_slice(b"PK\x03\x04payload");
        let stripped = strip_crx_header(&fake_crx).expect("should strip crx3");
        assert!(stripped.starts_with(b"PK\x03\x04"));
    }

    #[test]
    fn matches_chrome_url_patterns() {
        assert!(matches_url_pattern("<all_urls>", "https://www.youtube.com/watch?v=1"));
        assert!(matches_url_pattern("*://*.youtube.com/*", "https://m.youtube.com/watch?v=1"));
        assert!(!matches_url_pattern("*://*.bing.com/*", "https://www.google.com/"));
    }

    #[test]
    fn installs_and_injects_zip_extension() {
        let mut zip_buf = Vec::new();
        {
            let mut writer = zip::ZipWriter::new(Cursor::new(&mut zip_buf));
            let opts = zip::write::SimpleFileOptions::default();
            writer.start_file("manifest.json", opts).unwrap();
            writer
                .write_all(
                    br#"{
                      "manifest_version": 3,
                      "name": "Test Enhancer",
                      "version": "1.2.0",
                      "content_scripts": [{
                        "matches": ["*://*.youtube.com/*"],
                        "js": ["content.js"]
                      }]
                    }"#,
                )
                .unwrap();
            writer.start_file("content.js", opts).unwrap();
            writer.write_all(b"window.__testExtRan = true;").unwrap();
            writer.finish().unwrap();
        }

        let temp = std::env::temp_dir().join(format!("parrot_ext_test_{}", std::process::id()));
        let _ = fs::remove_dir_all(&temp);
        let installed = install_extension_bytes(&temp, &zip_buf).expect("should install");
        assert_eq!(installed.name, "Test Enhancer");

        let bundle = build_injection_bundle(&temp, "https://www.youtube.com/watch?v=abc", "document_idle");
        assert_eq!(bundle.matched_extensions, vec!["Test Enhancer"]);
        assert!(bundle.script.contains("window.__testExtRan = true;"));
        let _ = fs::remove_dir_all(&temp);
    }
}
