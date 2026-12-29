let basePromise;

export function mediaBase() {
  if (!basePromise) {
    basePromise = fetch("/__cursor/assets/media/photos/scene_organism.webp", { method: "GET" })
      .then((res) => (res.ok ? "/__cursor/assets/media" : "/media"))
      .catch(() => "/media");
  }
  return basePromise;
}

export async function photoUrl(name) {
  const base = await mediaBase();
  return `${base}/photos/${name}.webp`;
}

export async function soundUrl(name, format) {
  const base = await mediaBase();
  return `${base}/sounds/${name}.${format}`;
}
