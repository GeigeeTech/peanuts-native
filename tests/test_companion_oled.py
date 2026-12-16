"""OLED protection for a companion on a screen of its own (dev.peanuts.CompanionIdle, CompanionPage; Settings › Screens › OLED protection, on by default on
the AYN Thor only; the in-game menu's Peanuts tab for one game): the timing, the line's places and the device default on the JVM (app/src/jvmtest's
CompanionIdleJvmTest; skipped without a JDK), and the wiring: only the pages with a screen of their own get it, a touch on the page starts the minute over,
the black screen takes the tap that wakes it, frames are not drawn under it, and the in-game switch reaches the pages that show at once."""
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[1]
APP = REPO / 'app/src'
PEANUTS = APP / 'main/java/dev/peanuts'


def read(name):
    return (PEANUTS / name).read_text(encoding='utf-8')


@unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'no JDK')
class Jvm(unittest.TestCase):
    def test_jvm(self):
        with tempfile.TemporaryDirectory(prefix='companionidle_') as t:
            subprocess.run(['javac', '-encoding', 'UTF-8', '-Xlint:all', '-Werror', '-d', t, str(PEANUTS / 'CompanionIdle.java'),
                            str(APP / 'jvmtest/java/dev/peanuts/CompanionIdleJvmTest.java')], check=True)
            r = subprocess.run(['java', '-cp', t, 'dev.peanuts.CompanionIdleJvmTest'], capture_output=True, text=True)
            self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
            self.assertRegex(r.stdout, r'^ok \d+')


class Wiring(unittest.TestCase):
    def test_pure_java(self):
        self.assertNotIn('import android', read('CompanionIdle.java'), 'the JVM test compiles it without Android')

    def test_only_a_screen_of_its_own(self):
        self.assertIn('new CompanionPage(getContext(), getWindow(), gameName, false, true)', read('CompanionPresentation.java'))
        self.assertIn('new CompanionPage(this, p, i.getStringExtra("name"), false, true)', read('CompanionScreen.java'))
        self.assertIn('new CompanionPage(getContext(), getWindow(), gameName);', read('CompanionDialog.java'), 'over the game: opened on purpose')
        self.assertIn('new CompanionPage(game, null, game.getIntent().getStringExtra("name"), true);', read('CompanionBeside.java'), "beside it: the game's screen")
        page = read('CompanionPage.java')
        self.assertIn('this.ownScreen = ownScreen && !beside && window != null;', page)
        self.assertIn('if (ownScreen) {', page)
        self.assertIn('oled = PeanutsPrefs.companionOled(getContext(), Companion.runningTitleId());', page, "the game's own choice, else the setting")

    def test_default_by_device(self):
        prefs = read('PeanutsPrefs.java')
        self.assertIn('getBoolean("companion_oled", CompanionIdle.onByDefault(android.os.Build.MANUFACTURER, android.os.Build.MODEL))', prefs)
        game = prefs[prefs.index('public static boolean companionOled(Context c, String titleId)'):]
        self.assertIn('"peanuts_panel"', game[:game.index('}')], "a game's own choice is in the game process's file, as gamePage")

    def test_centre_pure_black_white_ring(self):
        page = read('CompanionPage.java')
        cover = page[page.index('private View makeCover()'):page.index('private void protect()')]
        self.assertIn('cover.setBackgroundColor(0xFF000000);', cover, "pure black: an OLED panel's pixels are off")
        self.assertIn('FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));', cover, 'the line in the centre')
        self.assertIn('new FrameLayout.LayoutParams(size, size, Gravity.CENTER)', cover, 'the ring in the centre')
        self.assertNotIn('setTranslation', page[page.index('private void protect()'):page.index('/** The pages that show now')], 'nothing moves off the centre')
        ring = read('CompanionRing.java')
        self.assertIn('paint.setColor(0xFFFFFFFF);', ring, 'only white')
        self.assertIn('CompanionIdle.ringArc(ms)', ring)
        self.assertNotIn('Bitmap', ring, 'drawn, no picture')
        protect = page[page.index('private void protect()'):page.index('/** The pages that show now')]
        self.assertIn('if (ra > 0f) ring.at(CompanionIdle.ringMs(since));', protect, 'it is drawn only while it shows')

    def test_in_game_switch(self):
        tab = (PEANUTS / 'ingame/PeanutsTab.java').read_text(encoding='utf-8')
        self.assertIn('if (dev.peanuts.Companion.oledHere()) {', tab, 'shown only while a companion has a screen of its own')
        self.assertIn('dev.peanuts.Companion.oled(a, on)', tab)
        comp = read('Companion.java')
        turn = comp[comp.index('public static void oled(android.content.Context c, boolean on)'):]
        self.assertLess(turn.index('PeanutsPrefs.companionOled(c, id, on);'), turn.index('CompanionPage.oledChanged(c);'), 'stored, then the pages follow it')
        page = read('CompanionPage.java')
        changed = page[page.index('static void oledChanged(Context c)'):page.index('private void uncover()')]
        self.assertIn('if (was) p.uncover("the in-game menu");', changed, 'off while black brings the page back')
        self.assertIn('live.add(this);', page)
        self.assertIn('live.remove(this);', page)

    def test_touches_and_frames(self):
        page = read('CompanionPage.java')
        touch = page[page.index('private boolean onPageTouch'):]
        self.assertLess(touch.index('idle.touched('), touch.index('tellPanel();'), 'every touch on the page starts the minute over, before anything else')
        cover = page[page.index('private View makeCover()'):page.index('private void protect()')]
        self.assertIn('return true;   // nothing under the cover gets this gesture', cover)
        self.assertIn('if (fresh && !covered())', page, 'no frame is drawn under the black screen')
        self.assertIn('Bridge.frameAgain()', page[page.index('private void uncover()'):])
        self.assertIn('if (idle != null && oled) protect();', page)
        oled = page[page.index('private void protect()'):page.index('/** How many pages show now')]
        self.assertNotIn('applyBrightness(', oled, "the black screen keeps the screen's brightness: black is off on OLED, and a lower one hid the line")
        self.assertIn('coverText.setTextColor(0xFFE0E0E0);', page, 'a line easy to read')
        self.assertNotIn('Bridge.present(false)', page[page.index('private void protect()'):page.index('void start()')], 'the runtime still sees the page shown')


if __name__ == '__main__':
    unittest.main()
