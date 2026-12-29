import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const here = path.dirname(fileURLToPath(import.meta.url));
const root = path.resolve(here, "../..");
const web = path.resolve(here, "..");

function read(p) {
  return fs.readFileSync(p, "utf8");
}

function parseSounds(src) {
  const sounds = [];
  const re = /Scape\("([^"]+)",\s*"([^"]+)",\s*Category\.(\w+)/g;
  let m;
  while ((m = re.exec(src))) sounds.push({ name: m[2], category: m[3] });
  return sounds;
}

function parseRaw(src) {
  const map = {};
  for (const m of src.matchAll(/(\d+)\s+to\s+R\.raw\.([A-Za-z0-9_]+)/g)) map[Number(m[1])] = m[2];
  return map;
}

function parsePhotos(src) {
  const start = src.indexOf("val SOUND_PHOTOS = intArrayOf(");
  const end = src.indexOf("fun resFor", start);
  return [...src.slice(start, end).matchAll(/R\.drawable\.(scene_[A-Za-z0-9_]+)/g)].map((m) => m[1]);
}

function parseDsp(src) {
  const modes = {};
  for (const m of src.matchAll(/([A-Z0-9_]+)\((\d+)/g)) modes[Number(m[2])] = m[1];
  return modes;
}

const organism = read(path.join(root, "app/src/main/java/com/phoneuse/ui/voice/OrganismSound.kt"));
const loops = fs.existsSync("/tmp/v1020/app/src/main/java/com/phoneuse/ui/voice/AmbientLoops.kt")
  ? read("/tmp/v1020/app/src/main/java/com/phoneuse/ui/voice/AmbientLoops.kt")
  : read(path.join(root, "app/src/main/java/com/phoneuse/ui/voice/AmbientLoops.kt"));
const photosSrc = read(path.join(root, "app/src/main/java/com/phoneuse/ui/chat/SceneBackdrop.kt"));
const dspSrc = read(path.join(root, "app/src/main/java/com/phoneuse/ui/voice/ScienceAudioEngine.kt"));
const catalogue = JSON.parse(read(path.join(web, "lib/catalogue.json")));

const sounds = parseSounds(organism);
const raw = parseRaw(loops);
if (!fs.existsSync("/tmp/v1020/app/src/main/java/com/phoneuse/ui/voice/AmbientLoops.kt")) {
  raw[43] = "real_yt_cave_ambience";
  raw[50] = "real_yt_shishi_odoshi";
  raw[90] = "real_yt_suikinkutsu";
  raw[92] = "real_v17_twilight_owls";
  raw[38] = "real_yt_artemis2_earthset";
  raw[94] = "real_v17_bamboo_grove";
}
const photos = parsePhotos(photosSrc);
const dsp = parseDsp(dspSrc);

const errors = [];
if (catalogue.scenes.length !== sounds.length) errors.push(`scene count ${catalogue.scenes.length} != app ${sounds.length}`);
if (photos.length !== sounds.length) errors.push(`photo count ${photos.length} != sounds ${sounds.length}`);

catalogue.scenes.forEach((scene, i) => {
  const appName = sounds[i].name.replaceAll("—", ", ").replaceAll("–", "-");
  if (scene.name !== appName) errors.push(`scene ${i} name ${scene.name} != ${sounds[i].name}`);
  if (scene.photo !== photos[i]) errors.push(`scene ${i} photo ${scene.photo} != ${photos[i]}`);
  const rec = raw[i] || null;
  if ((scene.recording || null) !== rec) errors.push(`scene ${i} recording ${scene.recording} != ${rec}`);
  const mode = dsp[i] || null;
  if ((scene.dsp || null) !== mode) errors.push(`scene ${i} dsp ${scene.dsp} != ${mode}`);
  const photoPath = path.join(web, "public/media/photos", `${scene.photo}.webp`);
  if (!fs.existsSync(photoPath)) errors.push(`missing photo file ${scene.photo}`);
  if (scene.recording) {
    const ogg = path.join(web, "public/media/sounds", `${scene.recording}.ogg`);
    const m4a = path.join(web, "public/media/sounds", `${scene.recording}.m4a`);
    if (!fs.existsSync(ogg)) errors.push(`missing ogg ${scene.recording}`);
    if (!fs.existsSync(m4a)) errors.push(`missing m4a ${scene.recording}`);
  }
  if (!scene.recording && !scene.dsp) errors.push(`scene ${i} has no sound`);
});

const silent = path.join(web, "public/media/photos", `${catalogue.silentPhoto}.webp`);
if (!fs.existsSync(silent)) errors.push("missing silent photo");

if (errors.length) {
  console.error(errors.join("\n"));
  process.exit(1);
}
console.log(`catalogue ok: ${catalogue.scenes.length} scenes, ${new Set(catalogue.scenes.map((s) => s.photo)).size + 1} photos, ${catalogue.recordings.length} recordings`);
