package com.commera.mobile.ui.features.webbridge

import com.commera.mobile.core.stores.StoreAccount
import com.commera.mobile.core.webbridge.WebBridgeParser
import com.commera.mobile.ui.navigation.DashboardDestination

/**
 * Generates document-start JS shims (`window.commeraMobile`, authenticated `/api/` fetch proxy,
 * Flow Engine.IO XHR handshake proxy), SPA readiness detector, and offline bridge demo HTML.
 */
internal object DashboardWebScripts {

    fun buildPreInjectScript(isFlowDestination: Boolean, isLive: Boolean): String {
        val liveBlock = if (!isLive) {
            ""
        } else {
            val flowBlock = if (!isFlowDestination) {
                ""
            } else {
                """
                if ((location.pathname === '/flow' || location.pathname.startsWith('/flow/')) && !window.__commeraFlowPatched) {
                  window.__commeraFlowPatched = true;
                  window.XMLHttpRequest = class extends XMLHttpRequest {
                    #origin;
                    #reply;
                    open(method, target, ...args) {
                      const url = new URL(target, document.baseURI);
                      const q = url.searchParams;
                      const handshake = method === 'GET' && url.pathname === '/socket.io/' &&
                        url.hostname === location.hostname && url.protocol === location.protocol &&
                        q.get('EIO') === '4' && q.get('transport') === 'polling' && !q.has('sid');
                      this.#origin = handshake ? url.origin : null;
                      this.#reply = null;
                      super.open(method, target, ...args);
                    }
                    send(body) {
                      if (!this.#origin) return super.send(body);
                      const origin = this.#origin;
                      const finish = (status, text) => {
                        if (this.#origin !== origin) return;
                        this.#reply = { status, text };
                        this.dispatchEvent(new Event('readystatechange'));
                      };
                      callNative('flowHandshake', origin)
                        .then(text => finish(200, text), () => finish(0, ''));
                    }
                    abort() {
                      this.#origin = null;
                      super.abort();
                    }
                    get readyState() { return this.#reply ? 4 : super.readyState; }
                    get status() { return this.#reply?.status ?? super.status; }
                    get responseText() { return this.#reply?.text ?? super.responseText; }
                    get response() { return this.#reply?.text ?? super.response; }
                  };
                }
                """.trimIndent()
            }

            """
            if (!window.__commeraFetchPatched) {
              window.__commeraFetchPatched = true;
              const origFetch = window.fetch.bind(window);
              window.fetch = async (input, init) => {
                const url = new URL(input instanceof Request ? input.url : input, document.baseURI);
                if (url.origin !== location.origin || !url.pathname.startsWith('/api/')) {
                  return origFetch(input, init);
                }
                const request = new Request(input, init);
                request.signal?.throwIfAborted?.();
                let body = null;
                if (request.method !== 'GET' && request.method !== 'HEAD') {
                  const blob = await request.blob();
                  if (blob.size > 0) {
                    body = await new Promise((resolve, reject) => {
                      const reader = new FileReader();
                      reader.onload = () => resolve(String(reader.result || '').split(',')[1] || '');
                      reader.onerror = () => reject(reader.error);
                      reader.readAsDataURL(blob);
                    });
                  }
                }
                request.signal?.throwIfAborted?.();
                const reply = await callNative('callApi', JSON.stringify({
                  url: request.url,
                  method: request.method,
                  body,
                  Accept: request.headers.get('accept'),
                  'Content-Type': request.headers.get('content-type')
                }));
                request.signal?.throwIfAborted?.();
                const bytes = reply.body ? Uint8Array.from(atob(reply.body), c => c.charCodeAt(0)) : null;
                const noBody = reply.status === 204 || reply.status === 205 || reply.status === 304;
                return new Response(noBody ? null : bytes, { status: reply.status, headers: reply.headers });
              };
            }
            $flowBlock
            """.trimIndent()
        }

        return """
            (() => {
              if (!window.__commeraCallbacks) {
                window.__commeraSeq = 0;
                window.__commeraCallbacks = {};
                window.__commeraResolve = (id, res, err) => {
                  const entry = window.__commeraCallbacks[id];
                  if (!entry) return;
                  delete window.__commeraCallbacks[id];
                  if (err) entry.reject(new Error(err)); else entry.resolve(res);
                };
              }
              const callNative = (fn, arg) => new Promise((resolve, reject) => {
                const id = 'c_' + (++window.__commeraSeq);
                window.__commeraCallbacks[id] = { resolve, reject };
                window.commeraBridge[fn](id, arg);
              });
              ${WebBridgeParser.injectedShimScript}
              $liveBlock
            })();
        """.trimIndent()
    }

    fun injectHeadScript(html: String, script: String): String {
        val scriptTag = "<script>$script</script>"
        val headMatch = HEAD_OPEN_REGEX.find(html)
        return if (headMatch != null) {
            val insertAt = headMatch.range.last + 1
            buildString(html.length + scriptTag.length + 2) {
                append(html, 0, insertAt)
                append('\n')
                append(scriptTag)
                append('\n')
                append(html, insertAt, html.length)
            }
        } else {
            "$scriptTag\n$html"
        }
    }

    val readinessScript: String = """
        (() => {
          const app = document.getElementById('app');
          const report = ready => window.commeraBridge && window.commeraBridge.postMessage(JSON.stringify({ dashboardReady: ready }));
          const ready = () => !app || Boolean(app.innerText.trim()) || Boolean(app.querySelector('[data-flow]')) || Boolean(app.shadowRoot && app.shadowRoot.childElementCount > 0);
          if (ready()) return report(true);
          let done = false;
          const finish = ok => {
            if (done) return;
            done = true;
            observer.disconnect();
            clearInterval(poller);
            clearTimeout(timer);
            report(ok);
          };
          const observer = new MutationObserver(() => { if (ready()) finish(true); });
          observer.observe(app, { childList: true, subtree: true, characterData: true, attributes: true });
          const poller = setInterval(() => { if (ready()) finish(true); }, 150);
          const timer = setTimeout(() => finish(false), 30000);
        })();
    """.trimIndent()

    fun bridgeDemoHtml(destination: DashboardDestination, store: StoreAccount?, isDark: Boolean): String {
        val storeName = escapeHtml(store?.storeName ?: "Commera")
        val host = escapeHtml(store?.hostDisplay ?: "")
        val title = escapeHtml(destination.title)
        val path = escapeHtml(destination.path)
        val themeClass = if (isDark) "theme-dark" else "theme-light"
        return """
            <!doctype html>
            <html lang="en" class="$themeClass">
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1" />
              <meta name="color-scheme" content="${if (isDark) "dark" else "light"}" />
              <style>
                :root { color-scheme: light dark; }
                body { margin: 0; padding: 20px; font-family: sans-serif; background: #f4f4f6; color: #191a1c; }
                .card { background: #ffffff; border: 1px solid #e9e9eb; border-radius: 18px; padding: 18px; margin-bottom: 14px; }
                h2 { margin: 0 0 6px; font-size: 20px; }
                .sub { margin: 0 0 14px; color: #696a70; font-size: 14px; }
                button {
                  display: block; width: 100%; min-height: 46px; margin: 8px 0; padding: 12px 14px;
                  border: 0; border-radius: 12px; font-size: 16px; font-weight: 600;
                  background: #ef6c13; color: #ffffff;
                }
                button.secondary { background: #fff0e4; color: #c45108; }
                html.theme-dark body { background: #101012; color: #fafafa; }
                html.theme-dark .card { background: #1d1d1f; border-color: #343437; }
                html.theme-dark .sub { color: #b1b1b8; }
                html.theme-dark button.secondary { background: #442c21; color: #ff9b52; }
                @media (prefers-color-scheme: dark) {
                  html:not(.theme-light) body { background: #101012; color: #fafafa; }
                  html:not(.theme-light) .card { background: #1d1d1f; border-color: #343437; }
                  html:not(.theme-light) .sub { color: #b1b1b8; }
                  html:not(.theme-light) button.secondary { background: #442c21; color: #ff9b52; }
                }
              </style>
            </head>
            <body>
              <div class="card">
                <h2>$title</h2>
                <p class="sub">$storeName · $host$path</p>
                <p class="sub">Embedded dashboard &amp; plugin WebView with <code>window.commeraMobile</code> bridge active.</p>
              </div>
              <div class="card">
                <h2>Test native JS bridge</h2>
                <p class="sub">Each button sends a message to Jetpack Compose through <code>commeraBridge</code>.</p>
                <button onclick="window.commeraMobile.setTitle('Summer Sale · Live')">Update native title</button>
                <button class="secondary" onclick="window.commeraMobile.toast('Saved from embedded dashboard')">Show native toast</button>
                <button class="secondary" onclick="window.commeraMobile.openScanner('scan_demo_1')">Request barcode scanner</button>
                <button class="secondary" onclick="window.commeraMobile.back()">Navigate back</button>
              </div>
            </body>
            </html>
        """.trimIndent()
    }

    private fun escapeHtml(raw: String): String =
        raw.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

    private val HEAD_OPEN_REGEX = Regex("<head(\\s[^>]*)?>", RegexOption.IGNORE_CASE)
}
