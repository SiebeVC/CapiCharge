package be.capicharge.browser

/** Name of the message listener object the WebView injects into every frame (P4.3). */
const val FIELD_LISTENER = "capiInput"

/**
 * Runs at the start of every page and frame (P4.3, P4.4). It reports text fields to the app
 * through [FIELD_LISTENER]:
 *
 * - `focus`: a field got focus (also autofocus), with its label, value and whether it's a password;
 * - `tap`: the user tapped a field, so the keyboard should open: focus within a second of a real
 *   touch (pages like Google cancel the touch, so no `click` follows), or a `click` on a field that
 *   already has focus;
 * - `blur`: no text field has focus any more.
 *
 * The app answers with `fill`: the script writes the text into the last field through the
 * native value setter (so React and similar frameworks notice) and fires `input` and `change`.
 * Then it acts like a phone keyboard's Next/Go key: if the form has another text field after this
 * one, that field gets focus and is reported as `tap` (the keyboard opens again for it);
 * otherwise it replies `filled` and the app presses Enter. Password values are never sent.
 */
val FIELD_SCRIPT = """
(function () {
  var bridge = window.$FIELD_LISTENER;
  if (!bridge || window.__capiField) return;
  window.__capiField = true;
  var field = null;
  var lastTouch = 0;
  var lastTap = 0;
  var textTypes = ['', 'text', 'search', 'email', 'url', 'tel', 'password', 'number'];

  function deep(el) {
    while (el && el.shadowRoot && el.shadowRoot.activeElement) el = el.shadowRoot.activeElement;
    return el;
  }
  function editable(el) {
    if (!el || el.disabled || el.readOnly) return false;
    if (el.isContentEditable || el.tagName === 'TEXTAREA') return true;
    return el.tagName === 'INPUT' && textTypes.indexOf((el.getAttribute('type') || '').toLowerCase()) >= 0;
  }
  function label(el) {
    var text = el.getAttribute('aria-label') || el.getAttribute('placeholder') || '';
    if (!text && el.labels && el.labels[0]) text = el.labels[0].innerText;
    return String(text || el.getAttribute('name') || '').trim().slice(0, 60);
  }
  function report(type, el) {
    var password = el.type === 'password';
    var value = password ? '' : (el.isContentEditable ? el.innerText : el.value) || '';
    bridge.postMessage(JSON.stringify({ type: type, label: label(el), value: value.slice(0, 500), password: password }));
  }

  function touched(e) { if (e.isTrusted) lastTouch = Date.now(); }
  window.addEventListener('pointerdown', touched, true);
  window.addEventListener('pointerup', touched, true);
  window.addEventListener('touchend', touched, true);

  document.addEventListener('focusin', function (e) {
    var el = deep(e.composedPath()[0]);
    if (!editable(el)) return;
    field = el;
    if (Date.now() - lastTouch < 1000) { lastTap = Date.now(); report('tap', el); } else report('focus', el);
  }, true);
  document.addEventListener('focusout', function () {
    setTimeout(function () {
      if (field && !editable(deep(document.activeElement))) bridge.postMessage('{"type":"blur"}');
    }, 0);
  }, true);
  document.addEventListener('click', function (e) {
    var el = deep(e.composedPath()[0]);
    if (!e.isTrusted || !editable(el) || Date.now() - lastTap < 1000) return;
    field = el;
    lastTap = Date.now();
    report('tap', el);
  }, true);

  bridge.onmessage = function (event) {
    var msg = JSON.parse(event.data);
    if (msg.type !== 'fill' || !field) return;
    var el = field;
    el.focus();
    if (el.isContentEditable) {
      document.execCommand('selectAll');
      document.execCommand('insertText', false, msg.text);
    } else {
      var proto = el.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
      Object.getOwnPropertyDescriptor(proto, 'value').set.call(el, msg.text);
      el.dispatchEvent(new Event('input', { bubbles: true }));
      el.dispatchEvent(new Event('change', { bubbles: true }));
    }
    var next = nextField(el);
    if (next) {
      field = next;
      next.focus();
      lastTap = Date.now();
      report('tap', next);
    } else {
      bridge.postMessage('{"type":"filled"}');
    }
  };

  function nextField(el) {
    if (!el.form) return null;
    var fields = Array.prototype.filter.call(el.form.elements, function (f) {
      return editable(f) && f.tagName !== 'TEXTAREA' && f.offsetParent !== null;
    });
    var i = fields.indexOf(el);
    return i >= 0 && i < fields.length - 1 ? fields[i + 1] : null;
  }
})();
"""
