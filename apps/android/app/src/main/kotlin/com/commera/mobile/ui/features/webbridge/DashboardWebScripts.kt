package com.commera.mobile.ui.features.webbridge

import com.commera.mobile.core.webbridge.WebBridgeParser

/**
 * Generates document-start JS shims (`window.commeraMobile`, authenticated `/api/` fetch proxy,
 * Flow Engine.IO XHR handshake proxy) and SPA readiness detector.
 */
internal object DashboardWebScripts {

    fun buildPreInjectScript(isFlowDestination: Boolean, isLive: Boolean, pageKey: String): String {
        val liveBlock = if (!isLive) {
            ""
        } else {
            val flowBlock = if (!isFlowDestination) {
                "Object.defineProperty(window, 'can_use_flow', { value: false });\n$HIDE_WEBSITE_BARS"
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
                window.commeraBridge[fn]('$pageKey', id, arg);
              });
              ${WebBridgeParser.shimScript(pageKey)}
              $liveBlock
            })();
        """.trimIndent()
    }

    /** The app already shows the page title and its own bottom bar. */
    private val HIDE_WEBSITE_BARS = """
        if (document.documentElement && !document.getElementById('commera-hide-bars')) {
          const style = document.createElement('style');
          style.id = 'commera-hide-bars';
          const title = 'h1:is([title="Customers"], [title="Discounts"], [title="Analytics"], [title="Settings"])';
          style.textContent = '[data-slot="mobile-nav"] { display: none !important; } ' +
            '[data-slot="mobile-shell"] header ' + title + ' { visibility: hidden; } ' +
            '[data-slot="mobile-shell"] header:has(' + title + '):not(:has(a, button, input)) { display: none !important; }';
          document.documentElement.append(style);
        }
    """.trimIndent()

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

    fun readinessScript(pageKey: String): String = """
        (() => {
          const app = document.getElementById('app');
          const report = ready => window.commeraBridge && window.commeraBridge.postMessage('$pageKey', JSON.stringify({ dashboardReady: ready }));
          const ready = () => !app || Boolean(app.textContent.trim()) || Boolean(app.querySelector('[data-flow]')) || Boolean(app.shadowRoot && app.shadowRoot.childElementCount > 0);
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

    private val HEAD_OPEN_REGEX = Regex("<head(\\s[^>]*)?>", RegexOption.IGNORE_CASE)
}
