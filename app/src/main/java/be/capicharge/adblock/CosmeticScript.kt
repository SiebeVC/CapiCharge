package be.capicharge.adblock

/** The object the page script talks to the app through (X.2). */
const val ADBLOCK_LISTENER = "capiAdblock"

/** Log tag; `adb shell setprop log.tag.CapiAdblock DEBUG` also logs every blocked URL. */
const val ADBLOCK_TAG = "CapiAdblock"

/**
 * Runs at the start of every page and frame (X.2): asks the app for the CSS that hides this
 * site's ad boxes and adds it as a style sheet. The app answers with "" when blocking is off here.
 */
const val COSMETIC_SCRIPT = """
(function () {
  var port = window.capiAdblock;
  if (!port) return;
  port.onmessage = function (event) {
    var css = event.data;
    if (!css) return;
    var add = function () {
      var style = document.createElement('style');
      style.textContent = css;
      (document.head || document.documentElement).appendChild(style);
    };
    if (document.documentElement) add(); else document.addEventListener('DOMContentLoaded', add);
  };
  port.postMessage('css');
})();
"""
