/* APP UPDATE NOTICE
   UPLOAD PATH: timetable/appnote.js
   Inside the Android app it shows a red notice, a red dot on the menu button and a "Get latest app" row in the menu
   when "appVersion" in timetable.json is higher than the version of the installed app.
   (The app opens the page as ...?appv=NUMBER. Older apps send nothing, so they count as version 0.) */
(function () {
  var APK = "https://abhijeet620380.github.io/Timetable.apk";
  var $ = function (i) { return document.getElementById(i); };
  var ICON = '<svg class="ic" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><polyline points="23 4 23 10 17 10"/><polyline points="1 20 1 14 7 14"/><path d="M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15"/></svg> ';

  if (!$("appnote-css")) {
    var st = document.createElement("style");
    st.id = "appnote-css";
    st.textContent =
      "#appnote{display:none;margin:0 0 10px;padding:10px 12px;background:#d62828;color:#fff;border-radius:6px;font-size:13px;text-align:center;line-height:1.5}" +
      "#appnote a{color:#fff;font-weight:700;text-decoration:underline}" +
      "#appnote button{margin-left:8px;background:none;border:0;color:#fff;font-size:18px;line-height:1;cursor:pointer}" +
      "#menubtn{position:relative}" +
      "#menudot{display:none;position:absolute;top:9px;right:9px;width:11px;height:11px;border-radius:50%;background:#ff3b30;border:2px solid #1f3a5f}";
    document.head.appendChild(st);
  }

  // Is this the Android app, and which version is installed?
  function status() {
    var ver = null, app = /^android-app:/.test(document.referrer || "");
    try {
      var q = new URLSearchParams(location.search).get("appv");
      if (q && /^\d+$/.test(q)) { ver = +q; sessionStorage.setItem("tt_appv", q); }
      else { var s = sessionStorage.getItem("tt_appv"); if (s !== null) ver = +s; }
      if (app) sessionStorage.setItem("tt_inapp", "1");
      if (sessionStorage.getItem("tt_inapp") === "1") app = true;
    } catch (e) {}
    try { if (window.matchMedia("(display-mode: standalone)").matches) app = true; } catch (e) {}
    if (ver !== null) app = true;
    return { app: app, ver: ver === null ? 0 : ver };
  }

  function show(d) {
    var st = status(), latest = d && +d.appVersion ? +d.appVersion : 0;
    var url = String((d && d.appUrl) || APK).replace(/"/g, ""), dis = 0;
    try { dis = +localStorage.getItem("tt_appdismiss") || 0; } catch (e) {}
    var n = $("appnote"), dot = $("menudot"), mi = $("mi-app");
    if (!n) { n = document.createElement("div"); n.id = "appnote"; var a = $("app"); if (a) a.insertBefore(n, a.firstChild); }
    if (!dot) { dot = document.createElement("span"); dot.id = "menudot"; var b = $("menubtn"); if (b) b.appendChild(dot); }
    if (!mi) {
      mi = document.createElement("a"); mi.id = "mi-app"; mi.className = "mi";
      mi.innerHTML = ICON + '<span class="mt">Get latest app<small>Download the newest version</small></span>';
      var m = $("menu"); if (m) m.insertBefore(mi, $("menuver"));
    }
    mi.href = url;
    mi.style.display = st.app ? "flex" : "none";
    var on = st.app && latest > st.ver && dis < latest;
    n.style.display = dot.style.display = on ? "block" : "none";
    if (on) {
      n.innerHTML = 'New app version available. <a href="' + url + '">Download the update</a><button type="button" id="appx" aria-label="Close">&times;</button>';
      $("appx").onclick = function () {
        try { localStorage.setItem("tt_appdismiss", String(latest)); } catch (e) {}
        n.style.display = dot.style.display = "none";
      };
    }
  }

  function load() {
    var saved = null;
    try { saved = JSON.parse(localStorage.getItem("timetable_data_v1") || "null"); } catch (e) {}
    show(saved);                                                   // from the copy saved on the phone (works offline)
    if (navigator.onLine) {
      fetch("timetable.json?t=" + Date.now(), { cache: "no-store" })
        .then(function (r) { return r.ok ? r.json() : null; })
        .then(function (d) { if (d) show(d); })
        .catch(function () {});
    }
  }
  load();
  document.addEventListener("visibilitychange", function () { if (!document.hidden) load(); });
})();
