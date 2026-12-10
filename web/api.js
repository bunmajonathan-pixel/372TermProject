/* LittleSteps Daycare Connect — UI-to-service bridge.
   On Android the native app injects window.LittleStepsNative (a @JavascriptInterface backed by
   the Java service layer and an on-device SQLite database). On a laptop the desktop dev server
   exposes the same router at POST /api/<method>. Either way the screens call Api.call(...). */
const Api = {
  call(method, args) {
    const body = JSON.stringify(args || {});
    let raw;
    if (window.LittleStepsNative) {
      raw = window.LittleStepsNative.call(method, body);
    } else {
      const x = new XMLHttpRequest();
      x.open('POST', 'api/' + method, false);
      x.setRequestHeader('Content-Type', 'application/json');
      x.send(body);
      raw = x.responseText;
    }
    const r = JSON.parse(raw);
    if (!r.ok) {
      const e = new Error(r.error.message);
      e.code = r.error.code;
      e.fields = r.error.fields || {};
      throw e;
    }
    return r.data;
  },
};
