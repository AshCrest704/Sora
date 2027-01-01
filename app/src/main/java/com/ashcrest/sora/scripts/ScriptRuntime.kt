package com.ashcrest.sora.scripts

import android.net.Uri
import android.webkit.WebView
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import okhttp3.OkHttpClient
import org.json.JSONObject
import java.security.SecureRandom

class ScriptRuntime(
    val tabId: Long,
    private val webView: WebView,
    store: GMValueStore,
    client: OkHttpClient,
    private val onLog: (String) -> Unit,
    private val onMenuCommandsChanged: (List<GmMenuCommand>) -> Unit,
) {

    private val random = SecureRandom()
    private val dispatchGlobalName = "__soraGmDispatch_${nonce(8)}"
    private val bridgeName = "__soraBridge_${nonce(12)}"
    private val bridge = GMApiBridge(
        webView = webView,
        store = store,
        client = client,
        dispatchGlobalName = dispatchGlobalName,
        onLog = onLog,
        onMenuCommand = { scriptId, token, commandId, title ->
            commands[commandId] = GmMenuCommand(tabId, token, commandId, scriptId, title)
            onMenuCommandsChanged(commands.values.toList())
        },
    )

    private val documentStartHandlers = mutableListOf<ScriptHandler>()
    private val commands = linkedMapOf<String, GmMenuCommand>()
    private val registeredScriptIds = mutableSetOf<Long>()
    private var currentPageUrl: String = ""

    init {
        webView.addJavascriptInterface(bridge, bridgeName)
    }

    fun resetForPage(url: String) {
        currentPageUrl = url
        bridge.clearScripts()
        commands.clear()
        onMenuCommandsChanged(emptyList())
        documentStartHandlers.forEach { runCatching { it.remove() } }
        documentStartHandlers.clear()
        registeredScriptIds.clear()
    }

    fun injectDocumentStart(scripts: List<UserScript>) {
        val target = scripts.filter { it.runAt == "document-start" }
        if (target.isEmpty()) return
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            target.forEach { script ->
                val (token, wrapper) = buildWrapper(script)
                runCatching {
                    val handler = WebViewCompat.addDocumentStartJavaScript(webView, wrapper, setOf("*"))
                    documentStartHandlers += handler
                    registeredScriptIds += script.id
                    bridge.registerScript(token, script, hostOf(currentPageUrl))
                }.onFailure { error ->
                    onLog("用户脚本 ${script.name} 启动注入失败：${error.message}")
                }
            }
        }
    }

    fun injectDocumentEnd(scripts: List<UserScript>, url: String, includeFallbackStart: Boolean = true) {
        currentPageUrl = url
        val host = hostOf(url)
        scripts.forEach { script ->
            val shouldInject = when (script.runAt) {
                "document-start" -> includeFallbackStart &&
                    !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
                else -> true
            }
            if (!shouldInject || script.id in registeredScriptIds) return@forEach
            val (token, wrapper) = buildWrapper(script)
            bridge.registerScript(token, script, host)
            registeredScriptIds += script.id
            webView.evaluateJavascript(wrapper, null)
        }
    }

    fun runMenuCommand(token: String, commandId: String) {
        val tokenLiteral = JSONObject.quote(token)
        val commandLiteral = JSONObject.quote(commandId)
        webView.evaluateJavascript(
            """
            (function(){
              var registry = window[${JSONObject.quote(dispatchGlobalName)}];
              var entry = registry && registry[$tokenLiteral];
              if (entry && typeof entry.runCommand === 'function') {
                entry.runCommand($commandLiteral);
              }
            })();
            """.trimIndent(),
            null,
        )
    }

    fun destroy() {
        documentStartHandlers.forEach { runCatching { it.remove() } }
        documentStartHandlers.clear()
        bridge.clearScripts()
        runCatching { webView.removeJavascriptInterface(bridgeName) }
    }

    private fun buildWrapper(script: UserScript): Pair<String, String> {
        val token = nonce(24)
        val grantsLiteral = JSONObject.quote(script.grants.joinToString("|"))
        val dispatchLiteral = JSONObject.quote(dispatchGlobalName)
        val bridgeLiteral = JSONObject.quote(bridgeName)
        val tokenLiteral = JSONObject.quote(token)
        val source = script.sourceCode
        val wrapper = """
            (function(){
              'use strict';
              var bridge = window[$bridgeLiteral];
              if (!bridge) return;
              var token = $tokenLiteral;
              var grants = new Set(($grantsLiteral).split('|').filter(Boolean));
              var pending = Object.create(null);
              var menuCallbacks = Object.create(null);
              var dispatchRegistry = window[$dispatchLiteral] || (window[$dispatchLiteral] = Object.create(null));

              dispatchRegistry[token] = {
                dispatch: function(requestId, payloadJson) {
                  var handlers = pending[requestId];
                  if (!handlers) return;
                  delete pending[requestId];
                  var payload;
                  try { payload = JSON.parse(payloadJson); } catch (e) { payload = { error: String(e) }; }
                  if (payload && payload.error) {
                    if (typeof handlers.onerror === 'function') handlers.onerror(payload);
                    return;
                  }
                  if (typeof handlers.onload === 'function') handlers.onload(payload);
                },
                runCommand: function(commandId) {
                  var callback = menuCallbacks[commandId];
                  if (typeof callback === 'function') callback();
                }
              };

              function warnMissing(name) {
                if (bridge && token) bridge.gmLog(token, '脚本调用了未声明的 ' + name);
              }

              var GM_getValue = function(key, defaultValue) {
                if (!grants.has('GM_getValue')) { warnMissing('GM_getValue'); return defaultValue; }
                var value = bridge.gmGetValue(token, String(key), defaultValue == null ? null : String(defaultValue));
                return value == null ? defaultValue : value;
              };
              var GM_setValue = function(key, value) {
                if (!grants.has('GM_setValue')) { warnMissing('GM_setValue'); return; }
                bridge.gmSetValue(token, String(key), String(value));
              };
              var GM_deleteValue = function(key) {
                if (!grants.has('GM_deleteValue')) { warnMissing('GM_deleteValue'); return; }
                bridge.gmDeleteValue(token, String(key));
              };
              var GM_listValues = function() {
                if (!grants.has('GM_listValues')) { warnMissing('GM_listValues'); return []; }
                try { return Object.keys(JSON.parse(bridge.gmListValues(token) || '{}')); }
                catch (e) { return []; }
              };
              var GM_addStyle = function(css) {
                if (!grants.has('GM_addStyle')) { warnMissing('GM_addStyle'); return null; }
                var style = document.createElement('style');
                style.textContent = String(css);
                (document.head || document.documentElement).appendChild(style);
                return style;
              };
              var GM_log = function() {
                if (!grants.has('GM_log')) { warnMissing('GM_log'); return; }
                var text = Array.prototype.slice.call(arguments).map(function(v) {
                  try { return typeof v === 'string' ? v : JSON.stringify(v); } catch (e) { return String(v); }
                }).join(' ');
                bridge.gmLog(token, text);
              };
              var GM_xmlhttpRequest = function(details) {
                if (!grants.has('GM_xmlhttpRequest')) { warnMissing('GM_xmlhttpRequest'); return; }
                var requestId = String(Date.now()) + '_' + Math.random().toString(36).slice(2);
                var handlers = {};
                Object.keys(details || {}).forEach(function(k) {
                  var lower = k.toLowerCase();
                  if (lower === 'onload' || lower === 'onerror' || lower === 'ontimeout' ||
                      lower === 'onabort' || lower === 'onreadystatechange') {
                    handlers[lower] = details[k];
                  }
                });
                pending[requestId] = handlers;
                var payload = {
                  method: details.method || 'GET',
                  url: String(details.url || ''),
                  headers: details.headers || {},
                  data: details.data == null ? null : String(details.data)
                };
                var immediateError = bridge.gmRequest(token, requestId, JSON.stringify(payload));
                if (immediateError) {
                  delete pending[requestId];
                  if (typeof handlers.onerror === 'function') handlers.onerror({ error: immediateError });
                }
              };
              var GM_registerMenuCommand = function(title, callback) {
                if (!grants.has('GM_registerMenuCommand')) { warnMissing('GM_registerMenuCommand'); return ''; }
                var id = 'command_' + Math.random().toString(36).slice(2);
                menuCallbacks[id] = callback;
                bridge.gmRegisterMenuCommand(token, id, String(title));
                return id;
              };
              var GM_notification = function() {
                GM_log('GM_notification 在当前版本尚未支持');
              };
              var unsafeWindow = window;

              try {
                (function() {
            $source
                }).call(window);
              } catch (error) {
                bridge.gmLog(token, '运行异常：' + (error && (error.stack || error.message) || String(error)));
              }
            })();
        """.trimIndent()
        return token to wrapper
    }

    private fun hostOf(url: String): String =
        runCatching { Uri.parse(url).host.orEmpty().lowercase() }.getOrDefault("")

    private fun nonce(length: Int): String {
        val chars = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        return buildString(length) {
            repeat(length) { append(chars[random.nextInt(chars.length)]) }
        }
    }
}
