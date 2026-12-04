package be.capicharge.browser

import android.annotation.SuppressLint
import android.webkit.WebSettings

/**
 * WebView settings for every tab (§8.7, P2.7). JavaScript is on because the web needs it; every
 * way for a page to reach the phone's files or app code is off. No `addJavascriptInterface` is
 * ever added.
 */
@SuppressLint("SetJavaScriptEnabled")
fun WebSettings.applyCapiDefaults(desktopSite: Boolean = false) {
    userAgentString = capiUserAgent(userAgentString, desktopSite)
    javaScriptEnabled = true
    domStorageEnabled = true

    allowFileAccess = false
    allowContentAccess = false
    @Suppress("DEPRECATION")
    allowFileAccessFromFileURLs = false
    @Suppress("DEPRECATION")
    allowUniversalAccessFromFileURLs = false
    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
    safeBrowsingEnabled = true
    setGeolocationEnabled(false)
    // New windows open as tabs, but only after a tap (P5.9): pages can't pop windows up on their own.
    javaScriptCanOpenWindowsAutomatically = false
    setSupportMultipleWindows(true)

    // Pinch zoom comes from the car (onScale -> zoomBy). No wide viewport: that also turns off
    // double-tap zoom, which quick taps on the car screen kept triggering.
    setSupportZoom(true)
    builtInZoomControls = true
    displayZoomControls = false
    useWideViewPort = false
    loadWithOverviewMode = false
}

/**
 * The WebView's user agent without the WebView markers (`; wv` and `Version/4.0`), so sites treat
 * CapiCharge as Chrome; Google sign-in refuses embedded WebViews.
 */
fun chromeUserAgent(webViewUserAgent: String): String =
    webViewUserAgent
        .replace("; wv)", ")")
        .replace(Regex("""Version/[\d.]+ """), "")

/**
 * Desktop Chrome on Linux (X.1): the device part becomes `X11; Linux x86_64` and `Mobile` goes, so
 * sites serve their desktop version. Netflix, for one, won't play in mobile browsers. Linux, not
 * Windows, because Android is Linux and Widevine works there; the Chrome version stays real.
 */
fun desktopUserAgent(chromeUserAgent: String): String =
    chromeUserAgent
        .replaceFirst(Regex("""\([^)]*\)"""), "(X11; Linux x86_64)")
        .replace(" Mobile Safari/", " Safari/")

/** The user agent CapiCharge sends: Chrome on Android, or desktop Chrome with [desktopSite] on. */
fun capiUserAgent(webViewUserAgent: String, desktopSite: Boolean): String =
    chromeUserAgent(webViewUserAgent).let { if (desktopSite) desktopUserAgent(it) else it }

/**
 * Runs at the start of every page and frame. Chrome has a `window.chrome` object and WebView
 * doesn't; sites such as VRT MAX check for it and otherwise take the browser for Safari. VRT MAX
 * then picked its FairPlay HLS stream, which can't play here ("Error 200", Shaka 4040), instead of
 * the Widevine DASH stream.
 */
const val CHROME_OBJECT_SCRIPT = "if (!window.chrome) { window.chrome = {}; }"

/**
 * Runs at the start of every page and frame. WebView's Widevine only accepts the robustness
 * `SW_SECURE_CRYPTO` (or none); `SW_SECURE_DECODE` and every `HW_*` level are refused. Players
 * such as Shaka ask for `SW_SECURE_DECODE` on any browser that isn't Android, so with desktop site
 * (X.1) on, VRT MAX found no usable DRM and showed "Schakel videobeveiliging (DRM) in". When a
 * Widevine request is refused, this asks again with `SW_SECURE_DECODE` lowered to
 * `SW_SECURE_CRYPTO`, for both `requestMediaKeySystemAccess` and `mediaCapabilities.decodingInfo`
 * (Shaka uses the latter). `HW_*` requests still fail, so a player never believes it has hardware
 * DRM and picks streams the licence server would refuse.
 */
const val DRM_FALLBACK_SCRIPT = """
(function () {
  if (window.capiDrmFallback) return;
  window.capiDrmFallback = true;
  function isWidevine(keySystem) { return String(keySystem).indexOf('com.widevine.') === 0; }
  function lower(cap) {
    return cap && cap.robustness === 'SW_SECURE_DECODE'
      ? Object.assign({}, cap, { robustness: 'SW_SECURE_CRYPTO' }) : cap;
  }
  function lowerAll(caps) { return caps && caps.map(lower); }
  function same(a, b) { return JSON.stringify(a) === JSON.stringify(b); }

  var request = navigator.requestMediaKeySystemAccess;
  if (request) navigator.requestMediaKeySystemAccess = function (keySystem, configs) {
    var self = this;
    return request.call(self, keySystem, configs).catch(function (error) {
      if (!isWidevine(keySystem) || !Array.isArray(configs)) throw error;
      var lowered = configs.map(function (config) {
        return Object.assign({}, config, {
          videoCapabilities: lowerAll(config.videoCapabilities),
          audioCapabilities: lowerAll(config.audioCapabilities)
        });
      });
      if (same(lowered, configs)) throw error;
      return request.call(self, keySystem, lowered).catch(function () { throw error; });
    });
  };

  var capabilities = navigator.mediaCapabilities;
  var decodingInfo = capabilities && capabilities.decodingInfo;
  if (decodingInfo) capabilities.decodingInfo = function (config) {
    var self = this;
    return decodingInfo.call(self, config).then(function (result) {
      var keys = config && config.keySystemConfiguration;
      if (result.supported || !keys || !isWidevine(keys.keySystem)) return result;
      var lowered = Object.assign({}, keys, { video: lower(keys.video), audio: lower(keys.audio) });
      if (same(lowered, keys)) return result;
      return decodingInfo.call(self, Object.assign({}, config, { keySystemConfiguration: lowered }))
        .then(function (retry) { return retry.supported ? retry : result; }, function () { return result; });
    });
  };
})();
"""

/**
 * Runs at the start of every page and frame. WebView has no `speechSynthesis` (text-to-speech),
 * which every browser has, so sites call it without checking. VTM GO calls
 * `speechSynthesis.cancel()` when playback starts; the `ReferenceError` sent it to its error page
 * ("Sorry, een fout aan onze kant"). This adds a silent one that speaks nothing and has no voices.
 */
const val SPEECH_STUB_SCRIPT = """
(function () {
  if ('speechSynthesis' in window) return;
  var noop = function () {};
  var synthesis = {
    speaking: false, pending: false, paused: false, onvoiceschanged: null,
    speak: noop, cancel: noop, pause: noop, resume: noop,
    getVoices: function () { return []; },
    addEventListener: noop, removeEventListener: noop,
    dispatchEvent: function () { return true; }
  };
  Object.defineProperty(window, 'speechSynthesis', { value: synthesis, configurable: true });
  if (!window.SpeechSynthesisUtterance) {
    window.SpeechSynthesisUtterance = function (text) {
      this.text = text || ''; this.lang = ''; this.voice = null;
      this.volume = 1; this.rate = 1; this.pitch = 1;
    };
  }
})();
"""

/**
 * True on Flutter web apps (e.g. Telenet TV after signing in). They handle input themselves and
 * don't scroll from simulated touch drags, only from wheel events (§8.3).
 */
const val FLUTTER_PAGE_SCRIPT = "!!document.querySelector('flutter-view, flt-glass-pane')"

/** Pauses every video and audio element, including ones inside web components' shadow roots. */
const val PAUSE_MEDIA_SCRIPT = """
(function pause(root) {
  root.querySelectorAll('video, audio').forEach(function (m) { m.pause(); });
  root.querySelectorAll('*').forEach(function (e) { if (e.shadowRoot) pause(e.shadowRoot); });
})(document);
"""
