"use client";

import { useEffect, useMemo, useRef, useState } from "react";
import { AudioEngine } from "../public/js/audio-engine.js";
import { mediaBase } from "../public/js/media-base.js";
import { categoryLabel, detectLang, detectQuestionLang, isRtl, langFromPath, LANGS, sceneName, t } from "../lib/i18n.js";
import { langPath } from "../lib/site-config.js";
import { buildIndex, kbAnswer } from "../lib/kb.js";
import { classifySafety } from "../lib/safety.js";

const LOGO_PATH =
  "M454.0 1480.7C453.7 1480.4 447.2 1479.5 439.4 1478.6C431.7 1477.8 422.7 1476.4 419.5 1475.5C416.2 1474.7 412.6 1474.0 411.5 1474.0C410.4 1474.0 405.4 1472.9 400.5 1471.5C395.5 1470.1 388.1 1468.0 384.0 1466.9C379.9 1465.8 375.6 1464.5 374.5 1464.0C373.4 1463.4 368.7 1461.7 364.0 1460.0C322.3 1444.9 284.0 1422.6 252.4 1394.8C200.1 1348.9 163.5 1296.5 142.2 1237.0C139.4 1229.0 138.4 1225.8 133.0 1207.1C129.3 1194.3 125.1 1171.4 122.9 1151.5C121.6 1139.8 121.6 1088.1 122.9 1076.5C125.8 1051.4 127.3 1043.5 133.6 1018.9C146.1 969.9 179.7 905.7 209.5 873.5C211.2 871.7 217.0 865.4 222.5 859.5C237.8 843.0 260.8 822.9 277.0 811.9C280.6 809.5 285.1 806.3 287.0 804.8C310.7 786.9 359.5 761.4 392.9 749.5C437.9 733.4 486.2 730.7 527.5 741.9C586.8 757.9 632.2 804.9 644.7 863.2C647.7 877.1 647.2 908.3 643.8 922.0C639.3 939.8 632.6 956.7 624.9 969.1C618.0 980.4 617.9 980.5 609.2 989.4C591.3 1007.7 575.5 1018.3 504.0 1059.8C498.8 1062.8 490.9 1067.6 486.5 1070.5C455.1 1090.8 441.4 1097.0 431.2 1095.5C411.3 1092.5 405.3 1085.7 387.0 1045.5C380.0 1030.1 378.7 1026.8 375.9 1018.6C374.3 1013.6 372.6 1008.9 372.1 1008.1C367.7 1001.1 345.9 1038.0 337.3 1067.0C325.7 1106.2 328.1 1141.4 345.0 1179.2C374.4 1244.9 450.2 1282.6 519.2 1265.8C524.3 1264.6 524.2 1262.2 518.6 1256.2C505.6 1242.3 481.8 1210.3 474.8 1197.4C470.9 1190.1 470.5 1188.9 470.2 1180.2C469.8 1171.0 469.8 1170.7 473.5 1163.4C479.7 1151.3 477.0 1153.1 549.7 1110.3C561.2 1103.5 571.9 1097.2 573.5 1096.1C603.8 1076.6 623.8 1067.0 647.0 1060.8C660.7 1057.1 701.3 1057.4 715.5 1061.2C746.4 1069.5 767.5 1081.4 787.6 1101.7C807.6 1122.0 818.6 1141.8 827.3 1173.5C830.4 1184.7 830.6 1231.0 827.7 1243.0C826.6 1247.1 824.7 1254.9 823.4 1260.2C812.3 1304.9 785.1 1346.8 746.5 1378.6C703.2 1414.3 649.2 1445.3 601.0 1462.1C591.9 1465.3 571.0 1471.3 562.0 1473.2C534.5 1479.1 523.5 1480.2 486.5 1480.7C468.9 1480.9 454.3 1480.9 454.0 1480.7Z M1203.0 1479.3C1181.6 1476.7 1158.4 1471.8 1139.5 1465.9C1106.0 1455.5 1056.4 1431.4 1028.8 1412.3C1024.2 1409.1 1017.9 1404.7 1014.6 1402.5C1011.4 1400.3 1004.0 1394.7 998.1 1390.0C992.3 1385.3 984.6 1379.3 981.0 1376.7C972.5 1370.4 954.3 1352.4 948.5 1344.6C922.3 1309.2 909.5 1282.2 900.9 1244.0C898.7 1234.4 898.5 1231.2 898.5 1207.5C898.5 1179.5 898.2 1181.9 905.0 1158.9C908.2 1148.2 917.7 1130.3 924.9 1121.3C926.4 1119.6 928.7 1116.5 930.3 1114.3C942.4 1097.4 969.8 1076.2 988.2 1069.5C1017.6 1058.6 1040.9 1055.2 1066.0 1058.0C1092.4 1060.9 1105.3 1066.7 1171.5 1106.0C1175.9 1108.6 1188.5 1116.0 1199.5 1122.5C1225.4 1137.8 1242.4 1148.5 1247.8 1153.0C1258.5 1161.8 1261.9 1179.5 1255.4 1193.0C1249.5 1205.3 1226.1 1238.0 1212.4 1252.9C1203.6 1262.5 1203.3 1265.3 1210.9 1266.5C1212.9 1266.8 1218.0 1267.7 1222.3 1268.5C1248.7 1273.5 1288.8 1266.3 1314.7 1251.9C1358.6 1227.4 1385.8 1190.7 1395.7 1142.5C1397.9 1131.4 1398.3 1095.5 1396.2 1085.0C1393.5 1071.4 1389.0 1057.1 1384.2 1047.0C1374.0 1025.6 1362.1 1008.0 1358.0 1008.0C1356.3 1008.0 1354.0 1011.8 1354.0 1014.5C1354.0 1017.3 1339.2 1052.4 1335.4 1058.5C1334.8 1059.6 1333.9 1061.5 1333.5 1062.8C1332.0 1067.8 1323.9 1080.8 1319.3 1085.3C1311.5 1093.2 1301.9 1096.7 1291.1 1095.7C1282.1 1094.9 1278.3 1092.9 1223.5 1059.8C1215.8 1055.2 1202.8 1047.4 1194.5 1042.5C1186.2 1037.7 1177.9 1032.7 1176.0 1031.5C1174.1 1030.2 1168.5 1026.9 1163.5 1024.0C1121.7 999.6 1095.5 966.1 1084.3 922.5C1081.4 911.1 1081.7 871.9 1084.8 859.0C1091.8 830.2 1102.7 811.6 1127.0 786.7C1135.0 778.5 1142.7 771.2 1144.2 770.4C1145.6 769.7 1150.3 766.5 1154.7 763.4C1170.9 751.6 1198.8 740.8 1222.2 737.1C1265.1 730.4 1318.3 739.2 1364.5 760.5C1416.5 784.5 1460.2 814.6 1498.9 852.8C1524.2 878.0 1539.0 896.5 1557.7 927.0C1567.2 942.3 1584.9 984.0 1589.4 1001.5C1590.2 1004.2 1591.9 1010.5 1593.4 1015.5C1610.1 1071.7 1610.2 1147.5 1593.6 1208.5C1587.9 1229.5 1583.0 1243.4 1574.9 1261.5C1551.8 1313.4 1517.3 1359.1 1472.6 1396.9C1417.9 1443.2 1353.6 1470.8 1280.2 1479.5C1263.8 1481.5 1220.0 1481.3 1203.0 1479.3Z M658.5 722.9C616.9 719.5 582.9 701.1 547.7 663.1C527.3 641.0 508.2 612.4 502.0 594.6C501.0 591.8 499.2 586.8 498.0 583.5C495.1 575.6 492.3 565.3 490.5 555.6C489.7 551.3 488.6 546.1 488.0 544.1C484.1 529.6 484.2 456.6 488.1 434.5C488.7 431.2 489.8 424.7 490.5 420.0C497.8 373.6 515.4 329.9 545.6 283.0C580.0 229.5 639.6 176.9 695.5 150.5C738.9 130.0 787.7 116.9 833.0 113.5C906.5 107.9 969.5 119.6 1032.6 150.5C1048.2 158.1 1073.1 172.3 1081.4 178.4C1115.2 202.9 1147.5 234.1 1168.7 262.5C1174.0 269.6 1183.9 283.7 1185.4 286.5C1186.3 288.1 1188.5 291.8 1190.2 294.5C1194.6 301.7 1205.6 322.3 1206.5 325.0C1206.9 326.3 1208.9 330.9 1211.0 335.4C1217.8 350.0 1227.9 379.5 1232.4 398.2C1236.4 414.5 1238.3 424.0 1241.0 443.0C1242.6 453.2 1243.3 506.8 1242.1 520.9C1236.1 593.1 1198.5 657.4 1138.6 698.0C1124.4 707.6 1109.3 714.1 1088.0 719.7C1076.3 722.8 1048.0 723.8 1028.1 721.9C991.2 718.3 946.1 689.0 923.6 654.1C921.0 650.0 918.4 645.7 917.9 644.6C917.4 643.4 916.6 641.8 916.1 641.0C911.6 633.9 904.4 614.5 901.9 603.0C898.3 586.4 897.9 577.2 898.2 511.0C898.6 436.2 898.2 439.8 908.1 429.8C917.8 420.0 923.5 418.8 957.0 419.2C972.0 419.5 988.0 420.3 998.2 421.5C1018.5 423.7 1019.0 423.6 1015.9 415.7C1007.8 394.9 985.7 366.9 964.4 350.5C932.0 325.5 903.3 316.4 859.7 317.2C827.6 317.9 808.4 323.1 781.5 338.8C753.2 355.2 723.8 387.5 712.6 414.4C708.9 423.2 709.3 423.3 734.7 420.9C762.6 418.3 795.1 418.3 803.8 421.0C815.9 424.8 820.9 428.8 825.7 439.0L829.4 446.5L829.4 517.5C829.4 581.8 829.3 589.3 827.7 596.5C816.4 647.5 793.2 679.4 748.4 705.4C723.9 719.6 692.4 725.8 658.5 722.9Z";

function photoUrl(name, root = "/media") {
  return `${root}/photos/${name}.webp`;
}

export default function ZenApp({ catalogue, knowledge, homeSite, initialLang = "en" }) {
  const scenes = catalogue.scenes;
  const strip = catalogue.strip;
  const kbIndex = useMemo(() => buildIndex(knowledge.entries), [knowledge]);
  const engineRef = useRef(null);
  const dragRef = useRef(null);

  const [lang, setLang] = useState(initialLang);
  const [sceneId, setSceneId] = useState(catalogue.defaultScene);
  const [silent, setSilent] = useState(false);
  const [sceneOn, setSceneOn] = useState(true);
  const [playing, setPlaying] = useState(false);
  const [menuOpen, setMenuOpen] = useState(false);
  const [plusOpen, setPlusOpen] = useState(false);
  const [immersive, setImmersive] = useState(false);
  const [dark, setDark] = useState(true);
  const [category, setCategory] = useState("BINAURAL");
  const [timerMin, setTimerMin] = useState(0);
  const [timerLeft, setTimerLeft] = useState(0);
  const [bellOn, setBellOn] = useState(true);
  const [historyOn, setHistoryOn] = useState(false);
  const [messages, setMessages] = useState([]);
  const [input, setInput] = useState("");
  const [thinking, setThinking] = useState(false);
  const [toast, setToast] = useState(null);
  const [phones, setPhones] = useState(false);
  const [breath, setBreath] = useState("");
  const [mediaRoot, setMediaRoot] = useState("/media");
  const [photoA, setPhotoA] = useState(photoUrl(scenes[catalogue.defaultScene].photo));
  const [photoB, setPhotoB] = useState(photoUrl(scenes[catalogue.defaultScene].photo));
  const [showB, setShowB] = useState(false);
  const photoReady = useRef(false);
  const showBRef = useRef(false);

  const scene = scenes[sceneId] || scenes[0];
  const currentPhoto = silent ? catalogue.silentPhoto : scene.photo;

  useEffect(() => {
    const storedLang = localStorage.getItem("tz_lang");
    const nextLang = detectLang({
      pathLang: langFromPath(window.location.pathname),
      search: window.location.search,
      stored: storedLang,
      navigatorLang: navigator.language,
    });
    setLang(nextLang);
    localStorage.setItem("tz_lang", nextLang);
    document.documentElement.lang = nextLang;
    document.documentElement.dir = isRtl(nextLang) ? "rtl" : "ltr";
    const keep = localStorage.getItem("tz_history") === "1";
    setHistoryOn(keep);
    if (keep) {
      try { setMessages(JSON.parse(localStorage.getItem("tz_messages") || "[]")); } catch (_) {}
    }
    const rawScene = localStorage.getItem("tz_scene");
    if (rawScene != null) {
      const saved = Number(rawScene);
      if (Number.isInteger(saved) && saved >= 0 && saved < scenes.length) setSceneId(saved);
    }
    mediaBase().then(setMediaRoot);
    engineRef.current = new AudioEngine();
    engineRef.current.onBreath = (ev) => setBreath(ev.label || "");
    if ("serviceWorker" in navigator) navigator.serviceWorker.register("/sw.js").catch(() => {});
    const onVis = () => engineRef.current?.handleVisibility();
    document.addEventListener("visibilitychange", onVis);
    window.addEventListener("focus", onVis);
    return () => {
      document.removeEventListener("visibilitychange", onVis);
      window.removeEventListener("focus", onVis);
    };
  }, [scenes.length]);

  useEffect(() => {
    localStorage.setItem("tz_scene", String(sceneId));
    const url = photoUrl(currentPhoto, mediaRoot);
    if (!photoReady.current) {
      photoReady.current = true;
      setPhotoA(url);
      setPhotoB(url);
      showBRef.current = false;
      setShowB(false);
    } else if (showBRef.current) {
      setPhotoA(url);
      showBRef.current = false;
      setShowB(false);
    } else {
      setPhotoB(url);
      showBRef.current = true;
      setShowB(true);
    }
    const neighbors = neighborScenes(sceneId);
    neighbors.forEach((s) => {
      const img = new Image();
      img.src = photoUrl(s.photo, mediaRoot);
    });
    if (playing && engineRef.current) {
      engineRef.current.playScene(scene, neighbors).catch(() => {});
    }
    if (scene.requiresHeadphones && !silent) {
      setPhones(true);
      const id = setTimeout(() => setPhones(false), 3500);
      return () => clearTimeout(id);
    }
    setPhones(false);
  }, [sceneId, silent, currentPhoto, mediaRoot]);

  useEffect(() => {
    if (!timerMin || timerLeft <= 0) return;
    const id = setTimeout(() => {
      if (timerLeft === 1) {
        engineRef.current?.pause();
        setPlaying(false);
        if (bellOn) engineRef.current?.playBell();
        setTimerMin(0);
        setTimerLeft(0);
      } else {
        setTimerLeft(timerLeft - 1);
      }
    }, 1000);
    return () => clearTimeout(id);
  }, [timerMin, timerLeft, bellOn]);

  useEffect(() => {
    if (!toast) return;
    const id = setTimeout(() => setToast(null), 1800);
    return () => clearTimeout(id);
  }, [toast]);

  useEffect(() => {
    if (historyOn) localStorage.setItem("tz_messages", JSON.stringify(messages.slice(-40)));
    else localStorage.removeItem("tz_messages");
    localStorage.setItem("tz_history", historyOn ? "1" : "0");
  }, [messages, historyOn]);

  function neighborScenes(id) {
    const pos = strip.indexOf(id);
    const prev = scenes[strip[(pos - 1 + strip.length) % strip.length]];
    const next = scenes[strip[(pos + 1) % strip.length]];
    return [prev, next];
  }

  function showToast(hdr, title) {
    setToast({ hdr, title });
  }

  async function unlockAndMaybePlay(start) {
    const engine = engineRef.current;
    if (!engine) return;
    await engine.unlock();
    if (start && !silent) {
      await engine.playScene(scene, neighborScenes(sceneId));
      setPlaying(true);
    }
  }

  function step(forward) {
    const pos = strip.indexOf(sceneId);
    const next = strip[(pos + (forward ? 1 : -1) + strip.length) % strip.length];
    setSilent(false);
    setSceneId(next);
    const s = scenes[next];
    showToast(categoryLabel(s.category, lang), sceneName(s, lang));
    unlockAndMaybePlay(true);
  }

  async function togglePlay() {
    await unlockAndMaybePlay(false);
    if (playing) {
      engineRef.current?.pause();
      setPlaying(false);
      showToast(t(lang, "soundOff"), silent ? t(lang, "noSound") : sceneName(scene, lang));
    } else {
      setSilent(false);
      await engineRef.current?.playScene(scene, neighborScenes(sceneId));
      setPlaying(true);
      showToast(t(lang, "soundOn"), sceneName(scene, lang));
    }
  }

  function applyTimer(mins) {
    setTimerMin(mins);
    setTimerLeft(mins * 60);
    if (mins > 0 && bellOn) engineRef.current?.playBell();
  }

  async function sendPrompt(raw) {
    const q = String(raw || "").trim();
    if (!q || thinking) return;
    setInput("");
    setPlusOpen(false);
    setImmersive(false);
    const userMsg = { id: Date.now(), user: true, text: q };
    const next = [...messages, userMsg];
    setMessages(next);
    setThinking(true);
    const safety = classifySafety(q);
    if (safety) {
      const text = safety === "crisis" ? t(lang, "crisis") : t(lang, "medical");
      setMessages([...next, { id: Date.now() + 1, user: false, text }]);
      setThinking(false);
      return;
    }
    const assistant = { id: Date.now() + 1, user: false, text: "", kb: false };
    setMessages([...next, assistant]);
    try {
      const res = await fetch("/api/chat", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          message: q,
          lang,
          history: next.slice(0, -1).map((m) => ({ user: m.user, text: m.text })),
        }),
      });
      if (!res.ok || !res.body) throw new Error("chat");
      const reader = res.body.getReader();
      const decoder = new TextDecoder();
      let buf = "";
      let text = "";
      let fallback = false;
      while (true) {
        const { value, done } = await reader.read();
        if (done) break;
        buf += decoder.decode(value, { stream: true });
        const parts = buf.split("\n\n");
        buf = parts.pop() || "";
        for (const part of parts) {
          const line = part.trim();
          if (!line.startsWith("data:")) continue;
          const ev = JSON.parse(line.slice(5).trim());
          if (ev.type === "token") {
            text += ev.text;
            setMessages((cur) => cur.map((m) => (m.id === assistant.id ? { ...m, text } : m)));
          } else if (ev.type === "fallback") {
            fallback = true;
          }
        }
      }
      if (!text || fallback) {
        const answerLang = detectQuestionLang(q, lang);
        const kb = kbAnswer(knowledge.entries, kbIndex, q, answerLang);
        const combined = text ? `${text}\n\n${kb}` : kb;
        setMessages((cur) => cur.map((m) => (m.id === assistant.id ? { ...m, text: combined, kb: true } : m)));
      }
    } catch (_) {
      const kb = kbAnswer(knowledge.entries, kbIndex, q, detectQuestionLang(q, lang));
      setMessages((cur) => cur.map((m) => (m.id === assistant.id ? { ...m, text: kb, kb: true } : m)));
    } finally {
      setThinking(false);
    }
  }

  function startDictation() {
    const Rec = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!Rec) return;
    const rec = new Rec();
    rec.lang = lang === "ru" ? "ru-RU" : lang === "zh" ? "zh-CN" : lang === "ja" ? "ja-JP" : lang === "ko" ? "ko-KR" : "en-US";
    rec.onresult = (ev) => {
      const spoken = ev.results?.[0]?.[0]?.transcript || "";
      if (spoken) setInput((cur) => (cur ? `${cur} ${spoken}` : spoken));
    };
    rec.start();
  }

  function onPointerDown(e) {
    if (menuOpen || messages.length) return;
    if (e.target.closest("button, textarea, a, .composer, .menu, .plus-menu")) return;
    dragRef.current = { x: e.clientX, y: e.clientY, id: e.pointerId };
  }
  function onPointerUp(e) {
    const d = dragRef.current;
    dragRef.current = null;
    if (!d || menuOpen || messages.length) return;
    const dx = e.clientX - d.x;
    const dy = e.clientY - d.y;
    if (Math.abs(dx) > 64 && Math.abs(dx) > Math.abs(dy) * 1.35) {
      step(dx < 0);
      return;
    }
    if (dy < -80 && Math.abs(dy) > Math.abs(dx) * 1.4) {
      if (!sceneOn) setSceneOn(true);
      else setMenuOpen(true);
      return;
    }
    if (dy > 80 && Math.abs(dy) > Math.abs(dx) * 1.4) {
      if (sceneOn) setSceneOn(false);
      return;
    }
    if (Math.abs(dx) < 8 && Math.abs(dy) < 8) {
      setPlusOpen(false);
      setImmersive((v) => !v);
    }
  }

  useEffect(() => {
    const onKey = (e) => {
      if (e.key === "ArrowRight") step(true);
      if (e.key === "ArrowLeft") step(false);
      if (e.key === "Escape") setMenuOpen(false);
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  });

  const cats = ["VIPASSANA_BREATH", "BINAURAL", "SCIENCE_MEDITATION", "NATURE"];
  const visibleIds = silent ? [] : strip.filter((id) => scenes[id].category === category);

  return (
    <div
      id="app"
      className={immersive ? "immersive" : ""}
      onPointerDown={onPointerDown}
      onPointerUp={onPointerUp}
    >
      <div className={`scene-layer ${sceneOn ? "" : "off"}`}>
        <div className={`scene-photo ${showB ? "" : "show"}`} style={{ backgroundImage: `url(${photoA})` }} />
        <div className={`scene-photo ${showB ? "show" : ""}`} style={{ backgroundImage: `url(${photoB || photoA})` }} />
        <div className="scene-fade" />
      </div>

      <div className="topbar">
        {messages.length ? (
          <button className="back-chip" onClick={() => setMessages([])}>← {t(lang, "meditate")}</button>
        ) : timerMin > 0 && timerLeft > 0 ? (
          <button className="timer-chip" onClick={() => setMenuOpen(true)}>
            {String(Math.floor(timerLeft / 60)).padStart(2, "0")}:{String(timerLeft % 60).padStart(2, "0")}
          </button>
        ) : null}
        <div className="spacer" />
        <button className="voice-btn" aria-label={t(lang, "voiceChat")} onClick={startDictation}>
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round">
            <path d="M5 8.5v7" />
            <path d="M10 3.5v17" />
            <path d="M15 6.5v11" />
            <path d="M20 9.5v5" />
          </svg>
        </button>
      </div>

      {messages.length === 0 ? (
        <div className="center">
          <button className="logo-btn" onClick={(e) => { e.stopPropagation(); togglePlay(); }} aria-label="Terhon Zen">
            {timerMin > 0 && timerLeft > 0 ? (
              <svg className="ring" viewBox="0 0 152 152">
                <circle cx="76" cy="76" r="72" fill="none" stroke="rgba(246,153,21,0.55)" strokeWidth="2.5"
                  strokeDasharray={`${2 * Math.PI * 72}`}
                  strokeDashoffset={`${2 * Math.PI * 72 * (1 - timerLeft / (timerMin * 60))}`}
                  transform="rotate(-90 76 76)" />
              </svg>
            ) : null}
            <div className={`logo-core ${playing ? "playing" : ""}`}>
              <div className="logo-glow" />
              <svg className="logo-mark" viewBox="70 20 1580 1520" aria-hidden="true">
                <g transform="translate(2 -100)">
                  <path fill="#F69915" fillRule="evenodd" d={LOGO_PATH} />
                </g>
              </svg>
            </div>
          </button>
          {breath && playing ? <div className="breath-label">{breath}</div> : (
            <div className="scene-name" dir="auto">{silent ? t(lang, "noSound") : sceneName(scene, lang)}</div>
          )}
        </div>
      ) : (
        <div className="chat open">
          {messages.map((m) => (
            <div key={m.id} className={`bubble ${m.user ? "user" : "assistant"}`}>
              {m.text}
              {m.kb ? <div className="kb-note">{t(lang, "kbNote")}</div> : null}
            </div>
          ))}
          {thinking ? <div className="thinking">{t(lang, "thinking")}</div> : null}
        </div>
      )}

      {!messages.length && !menuOpen && toast ? (
        <div className="toast">
          <div className="hdr">{toast.hdr}</div>
          <div className="ttl">{toast.title}</div>
        </div>
      ) : !messages.length && !menuOpen && phones ? (
        <div className="phones">{t(lang, "headphones")}</div>
      ) : null}

      <div className="composer-wrap">
        {!messages.length && !menuOpen ? <p className="privacy-line">{t(lang, "privacy")}</p> : null}
        <div className={`plus-menu ${plusOpen ? "open" : ""}`}>
          <button className="mini-btn" onClick={() => { setPlusOpen(false); setMenuOpen(true); }}>{t(lang, "menu")}</button>
          <button className="mini-btn" onClick={() => sendPrompt(t(lang, "vipassanaPrompt"))}>{t(lang, "vipassana")}</button>
        </div>
        <div className="composer">
          <button className="icon-btn" onClick={() => setPlusOpen((v) => !v)}>+</button>
          <textarea
            rows={1}
            value={input}
            placeholder={t(lang, "ask")}
            onChange={(e) => setInput(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === "Enter" && !e.shiftKey) {
                e.preventDefault();
                sendPrompt(input);
              }
            }}
          />
          <button className="icon-btn" onClick={startDictation} aria-label="mic">
            <svg viewBox="0 0 24 24" width="20" height="20" fill="currentColor"><path d="M12 14a3 3 0 0 0 3-3V6a3 3 0 0 0-6 0v5a3 3 0 0 0 3 3zm5-3a5 5 0 0 1-10 0H5a7 7 0 0 0 6 6.9V21h2v-3.1A7 7 0 0 0 19 11h-2z"/></svg>
          </button>
          <button className={`send-btn ${input.trim() ? "ready" : ""}`} onClick={() => sendPrompt(input)}>↑</button>
        </div>
      </div>

      <div className={`menu-scrim ${menuOpen ? "open" : ""}`} onClick={() => setMenuOpen(false)} />
      <div className={`menu ${menuOpen ? "open" : ""}`} onClick={(e) => e.stopPropagation()}>
        <div className="handle" />
        <div className="menu-head">
          <h1>Terhon Zen</h1>
          <button className="done" onClick={() => setMenuOpen(false)}>{t(lang, "done")}</button>
        </div>
        <div className="menu-body">
          <div className="tabs">
            <button className={`tab ${silent ? "on" : ""}`} onClick={() => { setSilent(true); setPlaying(false); engineRef.current?.pause(); setCategory(null); }}>{t(lang, "noSound")}</button>
            {cats.map((cat) => (
              <button
                key={cat}
                className={`tab ${!silent && category === cat ? "on" : ""}`}
                onClick={() => { setSilent(false); setCategory(cat); }}
              >
                {categoryLabel(cat, lang)}
              </button>
            ))}
          </div>
          {!silent ? visibleIds.map((id) => (
            <button
              key={id}
              className={`sound-row ${playing && sceneId === id ? "on" : ""}`}
              onClick={() => {
                setSilent(false);
                setSceneId(id);
                unlockAndMaybePlay(true);
              }}
            >
              <span className="name" dir="auto">{sceneName(scenes[id], lang)}</span>
              {playing && sceneId === id ? <span>●</span> : null}
            </button>
          )) : null}

          <div className="timer-row">
            <div className="label">{t(lang, "timer")}</div>
            <span className="muted">{t(lang, "bell")}</span>
            <button className={`switch ${bellOn ? "on" : ""}`} onClick={() => setBellOn((v) => !v)}><i /></button>
          </div>
          <div className="pills">
            {[0, 5, 10, 15, 30, 60].map((m) => (
              <button key={m} className={`pill ${timerMin === m ? "on" : ""}`} onClick={() => applyTimer(m)}>
                {m === 0 ? "∞" : `${m}m`}
              </button>
            ))}
          </div>

          <div className="theme-row">
            <div className="label" style={{ color: "#fff", flex: 1 }}>{t(lang, "darkTheme")}</div>
            <button className={`switch ${dark ? "on" : ""}`} onClick={() => setDark((v) => !v)}><i /></button>
          </div>

          <div className="lang-row">
            <div className="label">{t(lang, "language")}</div>
            <div className="pills">
              {LANGS.map((code) => (
                <button
                  key={code}
                  className={`pill ${lang === code ? "on" : ""}`}
                  onClick={() => {
                    localStorage.setItem("tz_lang", code);
                    window.location.assign(langPath(code));
                  }}
                >
                  {code}
                </button>
              ))}
            </div>
          </div>

          <div className="hist-row">
            <div>
              <div style={{ color: "#fff" }}>{t(lang, "history")}</div>
              <div className="muted">{t(lang, "historyHint")}</div>
            </div>
            <button className={`switch ${historyOn ? "on" : ""}`} onClick={() => setHistoryOn((v) => !v)}><i /></button>
          </div>

          <div className="footer-link">
            Rodion Farulev · <a href={homeSite} rel="noopener noreferrer">{t(lang, "homeLink")}</a>
          </div>
        </div>
      </div>
    </div>
  );
}
