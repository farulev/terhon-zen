# Ambient sounds: sources, licences and research basis

Bundled in `app/src/main/res/raw/` (alpha114; Popular side and pink/white loudness fix added in alpha116). Every source is CC0 or public domain, so no attribution is legally
required; credits are kept here anyway. Processing: mono, 44.1 kHz, loudness-matched, Ogg Vorbis q1.5 (~60 kbit/s).
Total added size about 3.0 MB (Science about 1.3 MB, Popular about 1.7 MB). The default sound stays the branded Terhon organism sound (assets/terhon_sonic). On the Brain home, swipe LEFT for the Science sounds below and swipe RIGHT for the Popular sounds; the organism sits in the middle.

Loudness (alpha116, ffmpeg ebur128 integrated LUFS): rain -18.7, bowl -20.8, café -21.7, bell -25.8, pink -20.0, white -25.6; popular sounds -21 to -24. In alpha114/115 the pink noise was nearly inaudible (-55.5 LUFS): the public-domain source is a 1/f signal with 99.9% of its energy below 20 Hz, which phone speakers cannot reproduce. alpha116 high-passes pink and white at 60 Hz and raises pink to about the loudness of rain and café; white stays slightly quieter on purpose. The other science files are unchanged.

## Meditation

| App file | Sound | Source | Author | Licence | Loop |
|---|---|---|---|---|---|
| ambient_bowl.ogg | Singing bowl | https://commons.wikimedia.org/wiki/File:SingingBowl1.ogg and File:SingingBowl2.ogg | BambooBeast | Public domain | two strikes, 16 s, tails wrapped onto the loop start (circular overlap-add) so the ring decays across the seam |
| ambient_bell.ogg | Temple bell | https://commons.wikimedia.org/wiki/File:Gong_or_bell_vibrant.ogg (originally pdsounds.org) | stephan | Public domain | second strike, 26 s loop, long ring wrapped onto the start (circular overlap-add) |

No research claim is made for these: they are for meditation and calm, not for performance.

## Focus (only sounds with some research support)

| App file | Sound | Source | Author | Licence | Loop | Research basis |
|---|---|---|---|---|---|---|
| ambient_rain.ogg | Rain | https://opengameart.org/content/rain-loopable (3.ogg of "Rain OGG.zip") | Ylmir | CC0 | 2 s equal-power crossfade | Rain sounds improved arithmetic performance, mainly in extroverts (PLOS ONE 2018, 13(2):e0192296); nature sounds can aid cognitive performance (Psychonomic Bull Rev 2018) |
| ambient_pink.ogg | Pink noise | https://commons.wikimedia.org/wiki/File:Pink.Noise.ogg | Bautsch (de.wikipedia) | Public domain | 1 s crossfade | Nigg et al., JAACAP 2024;63(8):778-788 (13 studies, 335 participants): white or pink noise gave a small benefit on attention tasks in children and young adults with ADHD or high ADHD symptoms (g = 0.25) and a small negative effect in people without ADHD (g = -0.21). Lab tasks only; keep it quiet and use only if it helps you |
| ambient_white.ogg | White noise | https://commons.wikimedia.org/wiki/File:White.Noise.ogg | Bautsch (de.wikipedia) | Public domain | 1 s crossfade | Same meta-analysis as pink noise (white and pink pooled together); mixed for people without ADHD. Kept deliberately quieter than the other sounds |
| ambient_cafe.ogg | Café | https://commons.wikimedia.org/wiki/File:Restaurant_ambience.ogg (originally pdsounds.org) | stephan | Public domain | 3 s crossfade | Moderate ambient noise (about 70 dB) raised creative cognition versus low or high noise (Mehta, Zhu and Cheema, Journal of Consumer Research 2012). Supports creative work, not detailed concentration |

## Popular (alpha116): chosen from market and popularity data

These six were picked from consumer surveys, YouTube view counts and Spotify stream counts, not from research on benefits. Rain is also at
the top of every ranking below (YouTube 399 M views; 34% of the UK survey; also on Spotify) and is already on the Science side. Figures were read on 14 Dec 2026; stream counts change daily.

| App file | Sound | Source | Author | Licence | Loop | Popularity evidence |
|---|---|---|---|---|---|---|
| ambient_storm.ogg | Thunderstorm | https://commons.wikimedia.org/wiki/File:Thunder_and_rain_on_a_v.ogg (30 s) joined with https://commons.wikimedia.org/wiki/File:Rain_and_thunder.ogg (19 s) | ezwa; Caesar | Public domain | 45 s, 2 s equal-power crossfades, levels matched | #1 of 12 soothing sounds by YouTube views: 409 M (HR News, 2024, https://hrnews.co.uk/the-worlds-most-preferred-soothing-sounds-ranked/). Most-streamed track in Spotify's "Sleep Sounds Ambient Noises" catalogue: "Thunderstorms", about 5.9 M streams (https://open.spotify.com/artist/1zL2evr0Tl2KJcHaLUbwc5). In the UK survey of 1,500 adults it was 8th, 16% (Boots Hearingcare, https://www.bootshearingcare.com/lifestyle/relaxing-vs-stressful-sounds/) |
| ambient_ocean.ogg | Ocean waves | https://commons.wikimedia.org/wiki/File:On_a_pebble_beach.ogg (originally pdsounds.org record 343) | earthcalling | Public domain | 3 s crossfade, 37 s | #1 relaxing sound in the UK survey: 42% (Boots Hearingcare, link above). YouTube 151 M views, #4 (HR News, link above) |
| ambient_fire.ogg | Fireplace | https://opengameart.org/content/fireplace-sound-loop | PagDev | CC0 | 2 s crossfade, 27 s | YouTube "fire crackling" 197 M views, #3 (HR News). UK survey #4, 23% (Boots Hearingcare). Owner liked it in alpha113 |
| ambient_forest.ogg | Forest birds | https://commons.wikimedia.org/wiki/File:Waidachswald_Oberschefflenz_Abend_20250616_2005.ogg (first 62 s of 3 min; Waidachs Forest, Germany, June 2025) | Evillan | CC0 | 3 s crossfade, 59 s | UK survey: "birds singing" #3, 33% (Boots Hearingcare). YouTube "birds singing" 41 M views, #6 (HR News). Replaces the alpha113 forest (OpenGameArt Forest_Ambience.mp3), which had a singing bowl mixed into it; this recording is plain forest birdsong, and a spectral check found no stable tonal component |
| ambient_stream.ogg | Stream | https://commons.wikimedia.org/wiki/File:Hemlock_stream.ogg | Dirtslayer | Public domain | 2 s crossfade, 19 s | YouTube "running stream" 43 M views, #5 (HR News). UK survey "running water" 20%, #6 (Boots Hearingcare) |
| ambient_brown.ogg | Brown noise | https://commons.wikimedia.org/wiki/File:Brownnoise.ogg | unknown (public domain on Commons) | Public domain | 1 s crossfade, 9 s, high-passed at 50 Hz | Weakest evidence of the six. A Spotify "Brown Noise for Sleeping" track by White Noise Radiance has about 23.0 M streams (https://open.spotify.com/artist/4H1DT9A2uoT7pTVRDSolnk); the #brownnoise TikTok tag shows about 139 M views (https://tiktokhashtags.com/hashtag/brownnoise/, third-party counter). Not covered by the ADHD meta-analysis above, so no benefit is claimed |

Not chosen: waterfall (36 M YouTube views), chirping crickets (24.9 M), wind (17.3 M; 17% in the UK survey) ranked lower; the most-viewed sounds were rain (Science side) and thunderstorm. The YouTube and survey figures are one ranking and one UK survey, not a global study, and the Spotify figures cover single tracks by single publishers.

## Considered and not included

Binaural beats: a 2019 meta-analysis (Garcia-Argibay et al., Psychological Research 83:357) reports a medium pooled effect (g = 0.45) across memory, attention, anxiety and pain, but the 22 studies are small, heterogeneous and need stereo headphones with specific carrier tones, so the evidence is mixed. Skipped.
Singing bowl and bell: the only direct evidence is an uncontrolled observational study (Goldsby et al. 2017, J Evid Based Complementary Altern Med 22:401, n = 62: less tension, anger, fatigue and low mood after a bowl meditation). Included as relaxation, not as a performance aid.
Nature sounds and attention restoration: Alvarsson et al. 2010 (IJERPH 7:1036, n = 40) found stress recovery tended to be faster with nature sounds than with noise; this supports rain as calming/restorative. Forest and ocean add nothing extra beyond rain in this evidence, so they are offered only on the Popular side.

## Removed in alpha114 from the research list, restored in alpha116 as Popular

Forest, fireplace, ocean, brown noise ("deep rumble") and the deep-focus drone were removed from the Science list. Fireplace, ocean and brown noise returned in alpha116 on the Popular side (re-processed), forest with a new clean recording; the drone stays out. Brown noise is popular but the 2024 meta-analysis
covers white and pink noise only; there is no solid evidence for brown. Originals are kept on the build box in
/workspace/terhon-phoneuse-rework/sounds/ (unused-in-alpha114/ for the encoded files), so they can be restored.
