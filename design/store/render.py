"""Builds the Play Store images from the raw emulator screenshots.

    python design/store/render.py

Inputs:  design/store/raw/{tr,en}/*.png   (captured with the debug DemoDataReceiver)
Outputs: design/store/final/{tr,en}/phone_*.png  (1080x1920)
         design/store/final/{tr,en}/feature_graphic.png  (1024x500)
Rendering uses headless Edge/Chrome so the app's own fonts (Baloo 2, Nunito) are used.
"""
import pathlib
import subprocess
import tempfile

ROOT = pathlib.Path(__file__).resolve().parent
APP = ROOT.parent.parent
FONTS = APP / "app/src/main/res/font"
CUTOUTS = ROOT.parent / "cutouts"
BROWSERS = [
    r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
    r"C:\Program Files\Google\Chrome\Application\chrome.exe",
]

INK, PAPER, CARD = "#1E4148", "#FBF4E6", "#FFFDF7"
ACCENTS = {"tangerine": "#F29A3A", "teal": "#68BEB1", "butter": "#F7D468",
           "blush": "#F2907F", "mint": "#A9DCB8", "sky": "#A7D3E8"}

# (raw file, accent, tilt in degrees, {lang: (headline, sub)})
SHOTS = [
    ("01_today", "tangerine", -1.2, {
        "tr": ("Her adım kedini<br>mutlu eder", "Adımların arka planda kendiliğinden sayılır."),
        "en": ("Every step makes<br>your cat happy", "Steps are counted for you in the background."),
    }),
    ("02_cat", "teal", 1.0, {
        "tr": ("Besle, sev,<br>birlikte büyüyün", "Kedinin tokluğu ve keyfi senin adımlarına bağlı."),
        "en": ("Feed, pet and<br>grow together", "Your cat's mood follows your daily walks."),
    }),
    ("09_walk", "blush", -1.0, {
        "tr": ("Tempolu yürü,<br>2 kat altın kazan", "Süper pati temposunda ödüller ikiye katlanır."),
        "en": ("Walk briskly,<br>earn 2× gold", "Hit Super paws pace and rewards double."),
    }),
    ("05_places", "butter", 1.2, {
        "tr": ("Şapkalar ve<br>mekânlarla süsle", "Yürüyerek kazandığın altınla gardırobu doldur."),
        "en": ("Dress it up with<br>hats and places", "Spend the gold you walked for in the wardrobe."),
    }),
    ("06_lake", "sky", -1.0, {
        "tr": ("Göl kıyısında<br>12 balığı topla", "Yürüyüş jetonlarınla olta at, defterini tamamla."),
        "en": ("Catch all 12 fish<br>at the lake", "Cast with your walk tokens and fill the log."),
    }),
    ("07_history", "mint", 1.0, {
        "tr": ("İlerlemeni<br>gün gün izle", "Haftalık grafikler, seriler ve tüm zamanlar."),
        "en": ("Track your progress<br>day by day", "Weekly charts, streaks and lifetime totals."),
    }),
    ("08_album", "butter", -1.2, {
        "tr": ("Hatıra defterini<br>doldur", "14 hatıra: ilk adımdan 500 km'ye kadar."),
        "en": ("Fill your<br>sticker album", "14 stickers, from first steps to 500 km."),
    }),
    ("03_shop", "tangerine", 1.0, {
        "tr": ("Reklam yok.<br>Sadece sen ve kedin.", "Tamamen ücretsiz, internet izni bile yok."),
        "en": ("No ads. Just you<br>and your cat.", "Completely free, works fully offline."),
    }),
]

FEATURE = {
    "tr": ("Yürü, kedin<br>mutlu olsun!", "Adımların mama, sevgi ve macera olur."),
    "en": ("Every step<br>feeds your cat!", "Steps become food, love and adventures."),
}


def font_faces() -> str:
    return f"""
@font-face {{ font-family: 'Baloo 2'; src: url('{(FONTS / "baloo2.ttf").as_uri()}'); font-weight: 400 800; }}
@font-face {{ font-family: 'Nunito'; src: url('{(FONTS / "nunito.ttf").as_uri()}'); font-weight: 200 1000; }}
"""


def paper_css(w: int, h: int) -> str:
    return f"""
{font_faces()}
* {{ margin: 0; padding: 0; box-sizing: border-box; }}
html, body {{ width: {w}px; height: {h}px; overflow: hidden; }}
body {{
  background: {PAPER};
  background-image: radial-gradient(rgba(30,65,72,.10) 2.2px, transparent 2.6px);
  background-size: 34px 34px;
  font-family: 'Nunito', sans-serif; color: {INK}; position: relative;
}}
"""


def phone_html(shot: pathlib.Path, accent: str, tilt: float, headline: str, sub: str) -> str:
    color = ACCENTS[accent]
    return f"""<!DOCTYPE html><html><head><meta charset="utf-8"><style>
{paper_css(1080, 1920)}
.blob {{ position: absolute; left: 50%; top: 560px; width: 1240px; height: 1240px; margin-left: -620px;
  border-radius: 50%; background: {color}; opacity: .55; }}
.head {{ position: absolute; top: 96px; left: 0; right: 0; text-align: center; padding: 0 70px; }}
h1 {{ font-family: 'Baloo 2'; font-weight: 800; font-size: 92px; line-height: .98; letter-spacing: -1px; }}
p {{ margin-top: 22px; font-size: 38px; font-weight: 600; color: #4F6A73; }}
.phone {{ position: absolute; top: 470px; left: 50%; width: 820px; margin-left: -410px;
  transform: rotate({tilt}deg); transform-origin: 50% 0; }}
.frame {{ border: 9px solid {INK}; border-radius: 74px; overflow: hidden; background: {CARD};
  box-shadow: 0 18px 0 {INK}; height: 1640px; }}
.frame img {{ width: 100%; display: block; }}
</style></head><body>
<div class="blob"></div>
<div class="head"><h1>{headline}</h1><p>{sub}</p></div>
<div class="phone"><div class="frame"><img src="{shot.as_uri()}"></div></div>
</body></html>"""


def feature_html(headline: str, sub: str) -> str:
    cat = (CUTOUTS / "cat_leap.png").as_uri()
    pal = (CUTOUTS / "cat_tuxedo_fishing.png").as_uri()
    hat = (CUTOUTS / "hat_straw.png").as_uri()
    fish = (CUTOUTS / "fish_golden_carp.png").as_uri()
    food = (CUTOUTS / "food_tuna.png").as_uri()
    return f"""<!DOCTYPE html><html><head><meta charset="utf-8"><style>
{paper_css(1024, 500)}
.sun {{ position: absolute; right: -60px; top: -110px; width: 620px; height: 620px; border-radius: 50%;
  background: {ACCENTS['butter']}; opacity: .75; }}
.hill {{ position: absolute; right: -160px; bottom: -360px; width: 760px; height: 520px; border-radius: 50%;
  background: {ACCENTS['mint']}; border: 7px solid {INK}; }}
.text {{ position: absolute; left: 58px; top: 70px; width: 470px; }}
.tag {{ display: inline-block; font-family: 'Baloo 2'; font-weight: 800; font-size: 30px; padding: 4px 22px 0;
  border: 4px solid {INK}; border-radius: 40px; background: {ACCENTS['tangerine']}; box-shadow: 0 5px 0 {INK}; }}
h1 {{ margin-top: 26px; font-family: 'Baloo 2'; font-weight: 800; font-size: 74px; line-height: .98; white-space: nowrap; }}
p {{ margin-top: 16px; font-size: 26px; font-weight: 700; color: #4F6A73; }}
.cat {{ position: absolute; right: 120px; bottom: 30px; width: 330px; transform: rotate(-6deg); }}
.pal {{ position: absolute; right: -18px; bottom: -8px; width: 185px; }}
.fly {{ position: absolute; width: 18px; height: 18px; border-radius: 50%; background: #FFF6B0; box-shadow: 0 0 14px 7px rgba(247,212,104,.85); }}
.hat {{ position: absolute; right: 168px; top: 64px; width: 175px; transform: rotate(-8deg); }}
.fish {{ position: absolute; right: 380px; bottom: 14px; width: 120px; transform: rotate(-14deg); }}
.food {{ position: absolute; right: 18px; top: 46px; width: 112px; transform: rotate(12deg); }}
</style></head><body>
<div class="sun"></div><div class="hill"></div>
<div class="text"><span class="tag">WalkKittie</span><h1>{headline}</h1><p>{sub}</p></div>
<img class="fish" src="{fish}"><img class="food" src="{food}">
<img class="cat" src="{cat}"><img class="pal" src="{pal}">
<span class="fly" style="right:520px;top:60px"></span><span class="fly" style="right:110px;top:150px"></span><span class="fly" style="right:330px;top:30px;transform:scale(.7)"></span>
</body></html>"""


def render(html: str, out: pathlib.Path, w: int, h: int) -> None:
    browser = next(b for b in BROWSERS if pathlib.Path(b).exists())
    out.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile("w", suffix=".html", delete=False, encoding="utf-8") as f:
        f.write(html)
        page = pathlib.Path(f.name)
    subprocess.run([
        browser, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--force-device-scale-factor=1",
        "--allow-file-access-from-files", f"--window-size={w},{h}", f"--screenshot={out}", page.as_uri(),
    ], check=True, capture_output=True)
    page.unlink()
    print("  ", out.relative_to(ROOT))


def main() -> None:
    for lang in ("tr", "en"):
        raw = ROOT / "raw" / lang
        final = ROOT / "final" / lang
        for i, (name, accent, tilt, text) in enumerate(SHOTS, start=1):
            headline, sub = text[lang]
            render(phone_html(raw / f"{name}.png", accent, tilt, headline, sub),
                   final / f"phone_{i:02d}_{name[3:]}.png", 1080, 1920)
        render(feature_html(*FEATURE[lang]), final / "feature_graphic.png", 1024, 500)


if __name__ == "__main__":
    main()
