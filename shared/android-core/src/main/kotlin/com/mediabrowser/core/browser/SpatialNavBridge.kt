package com.mediabrowser.core.browser

import android.webkit.JavascriptInterface
import android.webkit.WebView
import com.mediabrowser.core.remote.protocol.DpadKey
import com.mediabrowser.core.remote.protocol.InputMode
import org.json.JSONObject

class SpatialNavBridge(
    private val onStateChanged: (focusedInputActive: Boolean, isPlaying: Boolean) -> Unit
) {
    @JavascriptInterface
    fun onBridgeState(focusedInput: Boolean, playing: Boolean) {
        onStateChanged(focusedInput, playing)
    }

    fun injectInto(webView: WebView) {
        webView.evaluateJavascript(SPATIAL_NAV_JS, null)
    }

    fun dispatchDpad(webView: WebView, key: DpadKey) {
        val script = when (key) {
            DpadKey.UP -> "window.__mbNav && window.__mbNav.move('UP');"
            DpadKey.DOWN -> "window.__mbNav && window.__mbNav.move('DOWN');"
            DpadKey.LEFT -> "window.__mbNav && window.__mbNav.move('LEFT');"
            DpadKey.RIGHT -> "window.__mbNav && window.__mbNav.move('RIGHT');"
            DpadKey.OK -> "window.__mbNav && window.__mbNav.activate();"
            DpadKey.PLAY_PAUSE -> "window.__mbNav && window.__mbNav.togglePlay();"
            DpadKey.REWIND -> "window.__mbNav && window.__mbNav.seek(-10);"
            DpadKey.FAST_FORWARD -> "window.__mbNav && window.__mbNav.seek(10);"
            DpadKey.BACK, DpadKey.HOME -> return
        }
        webView.evaluateJavascript(script, null)
    }

    fun injectTextIntoFocusedField(
        webView: WebView,
        text: String,
        mode: InputMode,
        submit: Boolean
    ) {
        val escaped = JSONObject.quote(text)
        val appendFlag = mode == InputMode.APPEND
        val script = "window.__mbNav && window.__mbNav.setInputText($escaped, $appendFlag, $submit);"
        webView.evaluateJavascript(script, null)
    }

    companion object {
        const val JS_INTERFACE_NAME = "MediaBrowserBridge"

        private val SPATIAL_NAV_JS = """
            (function() {
              if (window.__mbNav) return;

              const style = document.createElement('style');
              style.textContent = `
                .__mb-focus {
                  outline: 3px solid #22D3EE !important;
                  outline-offset: 3px !important;
                  box-shadow: 0 0 18px rgba(34, 211, 238, 0.55) !important;
                  border-radius: 6px !important;
                  transition: outline 120ms ease, box-shadow 120ms ease !important;
                }
              `;
              document.head.appendChild(style);

              let currentEl = null;

              function getFocusables() {
                const selector = 'a[href], button, input:not([type="hidden"]), textarea, select, [role="button"], [tabindex]:not([tabindex="-1"]), video';
                return Array.from(document.querySelectorAll(selector)).filter(el => {
                  const rect = el.getBoundingClientRect();
                  const st = window.getComputedStyle(el);
                  return rect.width > 6 && rect.height > 6 && st.visibility !== 'hidden' && st.display !== 'none';
                });
              }

              function notifyHost() {
                const isInput = !!(currentEl && (currentEl.tagName === 'INPUT' || currentEl.tagName === 'TEXTAREA'));
                const video = document.querySelector('video');
                const isPlaying = !!(video && !video.paused && !video.ended);
                if (window.MediaBrowserBridge && window.MediaBrowserBridge.onBridgeState) {
                  window.MediaBrowserBridge.onBridgeState(isInput, isPlaying);
                }
              }

              function focusElement(el) {
                if (currentEl) currentEl.classList.remove('__mb-focus');
                currentEl = el;
                if (currentEl) {
                  currentEl.classList.add('__mb-focus');
                  currentEl.focus({ preventScroll: false });
                  currentEl.scrollIntoView({ behavior: 'smooth', block: 'center', inline: 'center' });
                }
                notifyHost();
              }

              function move(dir) {
                const items = getFocusables();
                if (!items.length) return;
                if (!currentEl || !document.contains(currentEl)) {
                  focusElement(items[0]);
                  return;
                }
                const from = currentEl.getBoundingClientRect();
                const fx = from.left + from.width / 2;
                const fy = from.top + from.height / 2;

                let best = null;
                let bestScore = Infinity;

                for (const el of items) {
                  if (el === currentEl) continue;
                  const r = el.getBoundingClientRect();
                  const cx = r.left + r.width / 2;
                  const cy = r.top + r.height / 2;
                  const dx = cx - fx;
                  const dy = cy - fy;

                  if (dir === 'RIGHT' && dx <= 4) continue;
                  if (dir === 'LEFT' && dx >= -4) continue;
                  if (dir === 'DOWN' && dy <= 4) continue;
                  if (dir === 'UP' && dy >= -4) continue;

                  const primary = (dir === 'LEFT' || dir === 'RIGHT') ? Math.abs(dx) : Math.abs(dy);
                  const secondary = (dir === 'LEFT' || dir === 'RIGHT') ? Math.abs(dy) : Math.abs(dx);
                  const score = primary + secondary * 2.5;
                  if (score < bestScore) {
                    bestScore = score;
                    best = el;
                  }
                }

                if (best) {
                  focusElement(best);
                } else if (dir === 'DOWN') {
                  window.scrollBy({ top: 320, behavior: 'smooth' });
                } else if (dir === 'UP') {
                  window.scrollBy({ top: -320, behavior: 'smooth' });
                }
              }

              function activate() {
                if (!currentEl) {
                  const items = getFocusables();
                  if (items.length) focusElement(items[0]);
                  return;
                }
                if (currentEl.tagName === 'VIDEO') {
                  togglePlay();
                } else {
                  currentEl.click();
                }
                notifyHost();
              }

              function togglePlay() {
                const video = document.querySelector('video');
                if (!video) return;
                if (video.paused) video.play(); else video.pause();
                notifyHost();
              }

              function seek(deltaSeconds) {
                const video = document.querySelector('video');
                if (!video) return;
                video.currentTime = Math.max(0, Math.min(video.duration || 1e9, video.currentTime + deltaSeconds));
              }

              function setInputText(text, append, submit) {
                let target = currentEl;
                if (!target || (target.tagName !== 'INPUT' && target.tagName !== 'TEXTAREA')) {
                  target = document.querySelector('input[type="search"], input[type="text"], input:not([type]), textarea');
                }
                if (!target) return;
                focusElement(target);
                target.value = append ? (target.value + text) : text;
                target.dispatchEvent(new Event('input', { bubbles: true }));
                target.dispatchEvent(new Event('change', { bubbles: true }));
                if (submit) {
                  const form = target.closest('form');
                  if (form) form.submit();
                  else target.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, bubbles: true }));
                }
              }

              window.__mbNav = { move, activate, togglePlay, seek, setInputText };
            })();
        """.trimIndent()
    }
}
