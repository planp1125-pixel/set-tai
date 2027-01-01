package com.combo.monkeycompanion.visits

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.combo.monkeycompanion.TestPaths
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.ui.PopPalNavBar
import com.combo.monkeycompanion.ui.PopPalTopBar
import com.combo.monkeycompanion.ui.SettaiDesignTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/**
 * v10.115 (guest powers plan, step 1): the new Home and the Play screen, drawn to build/test-out/peek/ so CI prints
 * them (phone size, 411 x 891 dp). The rules (day parts, character switches, picker order) are checked too.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class HomePlayPreviewTest {
    private val hour = 3_600_000L

    @Test fun dayPartsFollowTheClock() {
        assertEquals(DayPart.MORNING, dayPart(7))
        assertEquals(DayPart.AFTERNOON, dayPart(13))
        assertEquals(DayPart.EVENING, dayPart(17))
        assertEquals(DayPart.NIGHT, dayPart(22))
        assertEquals(DayPart.NIGHT, dayPart(3))
    }

    @Test fun aSwitchedCharacterIsNewForADay() {
        val now = 1_000_000_000L
        val priya = VisitProfile("priya", "natya", "Priya")
        val (first, fresh0) = FriendLooks.update(emptyMap(), listOf(priya), now)
        assertTrue("first sight is not a switch", fresh0.isEmpty())
        val (second, fresh1) = FriendLooks.update(first, listOf(priya.copy(character = "zoe")), now + hour)
        assertEquals("zoe", fresh1["priya"])
        val (_, fresh2) = FriendLooks.update(second, listOf(priya.copy(character = "zoe")), now + 26 * hour)
        assertTrue("gone after a day", fresh2.isEmpty())
        assertEquals(second, FriendLooks.decode(FriendLooks.encode(second)))
    }

    @Test fun pickerPutsEndingStreaksFirst() {
        val now = System.currentTimeMillis()
        val recent = VisitPeer(VisitProfile("a", "monkey"), 0, latest = now, streak = 3, streakEndsAt = now + 30 * hour)
        val ending = VisitPeer(VisitProfile("b", "monkey"), 0, latest = now - 9 * hour, streak = 5, streakEndsAt = now + 3 * hour)
        assertEquals(listOf("b", "a"), pickerOrder(listOf(recent, ending), now).map { it.profile.handle })
        assertTrue(streakEndsTonight(ending, now))
        assertFalse(streakEndsTonight(recent, now))
    }

    @Test fun playHasFiveTabsAndPowersStartWithYou() {
        assertEquals(5, playTabs.size)
        val me = CharacterRegistry.byId("natya")!!
        val faces = powerFaces(me)
        assertEquals(PowerFace.Mine(me), faces[0])
        assertEquals(PowerFace.Everyone, faces[1])
        assertTrue(powerCards(null, PowerFace.Everyone).none { it.kind == VisitKind.POWER })
        assertTrue(powerCards(null, PowerFace.Mine(me)).isNotEmpty())
    }

    @Test fun shareTextHasStoreLinkAndUsername() {
        val text = sharePopPalText("mani")
        assertTrue(text.contains("https://play.google.com/store/apps/details?id=com.planplabs.poppal&referrer="))
        assertTrue(text.contains("@mani"))
    }

    @Test fun theStoreLinkCarriesTheUsernameThroughTheInstall() {
        val link = InstallInvite.storeLink("mani_k")
        val referrer = android.net.Uri.parse(link).getQueryParameter("referrer")
        assertEquals("utm_source=poppal&poppal_user=mani_k", referrer)
        assertEquals("mani_k", InstallInvite.usernameFrom(referrer))
        assertEquals("mani", InstallInvite.usernameFrom("poppal_user=%40Mani&utm_source=poppal"))
        assertEquals(null, InstallInvite.usernameFrom("utm_source=google-play&utm_medium=organic"))
        assertEquals(null, InstallInvite.usernameFrom("poppal_user=a"))
    }

    @Test fun sendingToSeveralFriendsReadsPlainly() {
        assertEquals("Sent to Priya!", sentSummary(listOf("Priya"), emptyList()))
        assertEquals("Sent to Priya and Bala!", sentSummary(listOf("Priya", "Bala"), emptyList()))
        assertEquals("Sent to 3 friends! (not to Anu)", sentSummary(listOf("A", "B", "C"), listOf("Anu")))
        assertTrue(VisitKind.POWER.isSurprise && VisitKind.CRACK.isSurprise && !VisitKind.CAKE.isSurprise)
        assertEquals(SURPRISE_PROMPT, VisitKind.DRAGON_FIRE.defaultPrompt)
    }

    @Test fun aSendSaysWhoGotIt() {
        assertEquals("Asha, Ravi and Meena", namesLine(listOf("Asha", "Ravi", "Meena")))
        assertEquals("Asha, Ravi, Meena and 2 more", namesLine(listOf("Asha", "Ravi", "Meena", "Bala", "Anu")))
        val going = SendNotice("🔥 Heat vision", listOf("Asha", "Ravi"))
        assertEquals("Sending to 2 friends…", going.headline)
        val done = going.copy(sent = listOf("Asha", "Ravi"), done = true)
        assertTrue(done.ok)
        assertEquals("Sent to 2 friends", done.headline)
        assertEquals("🔥 Heat vision went to Asha and Ravi.", done.details)
        val part = going.copy(sent = listOf("Asha"), failed = listOf("Ravi"), reason = "Couldn't reach PopPal. Check your internet.", done = true)
        assertFalse(part.ok)
        assertEquals("Sent to 1 of 2", part.headline)
        assertTrue(part.details.contains("Not sent to Ravi: Couldn't reach PopPal"))
        assertEquals("Not sent", going.copy(failed = listOf("Asha", "Ravi"), done = true).headline)
    }

    @Test fun newUsersHearAboutTheLockedPowers() {
        assertEquals("I know 3 more tricks! ⭐ 8 more stars to open the next.", StarRules.moreTricks(3, 12, 1))
        assertEquals("I know 1 more trick! ⭐ You have 10 stars: open PopPal to unlock one.", StarRules.moreTricks(1, 12, 0))
        assertFalse(StarRules.teaseNow(1, 0)); assertFalse(StarRules.teaseNow(2, 0))
        assertTrue(StarRules.teaseNow(3, 0)); assertTrue(StarRules.teaseNow(6, 4))
        assertFalse("peeks stop after a few", StarRules.teaseNow(9, StarRules.TEASE_MAX))
        assertEquals("🎉 I learned Colour show! Double-tap me to see it.", StarRules.learnedLine("Professor", "Colour show", mine = true))
        assertEquals("🎉 Natya learned Rain dance! Find it in Play.", StarRules.learnedLine("Natya", "Rain dance", mine = false))
    }

    @Test fun starsHowAndEarnPreview() {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        ctx.getSharedPreferences("settai_stars", 0).edit().clear().putInt("total", 12).commit()
        draw("stars-how.png") {
            Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                HeartStrip(0, stars = 12, nextUnlock = "your next power" to 20)
                StarEarnChip(StarEarn(1, StarRules.watchedReason("Priya")))
                StarEarnChip(StarEarn(1, StarRules.PLAY_REASON, pickReady = true))
            }
        }
    }

    @Test fun sendNoticePreview() {
        val ok = SendNotice("✨ Zoom’s Heat vision", listOf("Asha", "Ravi", "Meena"), sent = listOf("Asha", "Ravi", "Meena"), done = true)
        val part = ok.copy(sent = listOf("Asha", "Ravi"), failed = listOf("Meena"), reason = "Couldn't reach PopPal. Check your internet.")
        draw("play-sent-box.png") {
            Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SendNoticeCard(ok.copy(done = false, sent = emptyList()), spinner = false) {}   // an endless spinner never lets the test go idle
                SendNoticeCard(ok) {}
                SendNoticeCard(part) {}
            }
        }
    }

    @Test fun aWatchedPowerSaysWhatItWas() {
        val natya = CharacterRegistry.byId("natya")!!
        val pw = VisitPowerShow.sendable(natya).first()
        val m = VisitMessage(1, "priya", natya.id, "✨ Superpower", VisitKind.POWER, power = pw.id)
        assertEquals("${natya.name}: ${pw.title}", m.surpriseTitle())
    }

    @Test fun starsOnlyGoUpAndRespectTheirCaps() {
        val day = java.time.LocalDate.of(2026, 12, 27)
        var l = StarRules.Ledger()
        l = StarRules.friendWatched(l, "priya", day).first
        val (again, none) = StarRules.friendWatched(l, "priya", day)
        assertEquals("one star per friend per day", 0, none)
        l = StarRules.friendWatched(again, "bala", day).first
        l = StarRules.playDay(l, day).first
        assertEquals(0, StarRules.playDay(l, day).second)
        val (afterSling, got) = StarRules.sling(l, 4, 5)
        assertEquals("a Slingshot level gives at most its 3 stars", 3, got)
        assertEquals("each level star counts once", 0, StarRules.sling(afterSling, 4, 2).second)
        assertEquals(2, StarRules.sling(afterSling, 5, 2).second)
        assertEquals(6, afterSling.total)
        val (shared, ten) = StarRules.shared(afterSling, "clip", day)
        assertEquals(10, ten); assertEquals(0, StarRules.shared(shared, "clip", day).second)
        assertEquals(10, StarRules.shared(shared, "app", day).second)
        val later = StarRules.pruned(shared, day.plusDays(30))
        assertEquals("old keys go, the total stays", 16, later.total)
        assertTrue("dated keys go; a level's stars stay counted", later.keys.all { it.startsWith("sl:") })
    }

    @Test fun aDailyGiftPilesUpAndTenStarsOpenAnyPower() {
        assertEquals(12, StarRules.balance(12, 0)); assertEquals(2, StarRules.balance(12, 1))
        assertEquals(1, StarRules.picksLeft(12, 0)); assertEquals(0, StarRules.picksLeft(12, 1))
        assertEquals(8, StarRules.starsToNextPick(12, 1))
        assertEquals("8 more stars to open it", StarRules.lockLine(12, 1))
        assertEquals("Open it for 10 ⭐", StarRules.lockLine(12, 0))
        val day = java.time.LocalDate.of(2026, 12, 27)
        assertEquals("the first open gives today's gift", 1, StarRules.giftDays(null, day))
        assertEquals("people already using it get every day since install", 5, StarRules.giftDays(null, day, day.minusDays(4)))
        assertEquals("but at most 30 days", 30, StarRules.giftDays(null, day, day.minusDays(200)))
        assertEquals("missed days pile up", 3, StarRules.giftDays(day.minusDays(3), day))
        assertEquals("once a day", 0, StarRules.giftDays(day, day))
        assertEquals("a clock moved back gives nothing", 0, StarRules.giftDays(day.plusDays(2), day))
        assertEquals("Daily gifts for 3 days", StarRules.giftReason(3))

        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        ctx.getSharedPreferences("settai_stars", 0).edit().clear().commit()
        assertTrue(Stars.dailyCheck(ctx))
        assertFalse("one gift a day", Stars.dailyCheck(ctx))
        assertEquals(StarRules.DAILY_GIFT, Stars.balance(ctx))
        val natya = CharacterRegistry.byId("natya")!!
        val second = Stars.powersOf(natya)[1]
        assertTrue("the first power is open", Stars.powerOpen(ctx, natya, Stars.freePower(natya)!!))
        assertFalse(Stars.powerOpen(ctx, natya, second))
        assertTrue(Stars.pick(ctx, natya, second))
        assertTrue(Stars.powerOpen(ctx, natya, second))
        assertEquals("spent", 0, Stars.balance(ctx))
        assertFalse("not enough stars", Stars.pick(ctx, natya, Stars.powersOf(natya).last()))
        assertTrue("tests without a phone run unlocked", Stars.powerSends(null, natya, Stars.powersOf(natya).last()))
    }

    @Test fun theThirtyDayCapNeverTouchesActiveUsers() {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        val prefs = ctx.getSharedPreferences("settai_stars", 0)
        val natya = CharacterRegistry.byId("natya")!!
        val opened = Stars.powersOf(natya)[1]
        val day = java.time.LocalDate.of(2026, 12, 27)

        // a new install of this build, installed 200 days ago: the one-time first gift stops at 30 days
        prefs.edit().clear().commit()
        assertTrue(Stars.dailyCheck(ctx, day, installedAt = day.minusDays(200)))
        assertEquals(300, Stars.total(ctx))

        // someone who already got an uncapped first gift (v10.120.7) and opened a power keeps every star and the power
        prefs.edit().clear().putInt("total", 2000).putString("gift_day", day.minusDays(1).toString())
            .putStringSet("picked", setOf("natya:${opened.id}")).commit()
        assertTrue(Stars.powerOpen(ctx, natya, opened))
        assertTrue(Stars.dailyCheck(ctx, day, installedAt = day.minusDays(200)))
        assertEquals("their stars stay, plus today's normal gift", 2010, Stars.total(ctx))
        assertEquals("spent stars stay spent", 2000, Stars.balance(ctx))
        assertTrue("the opened power stays open", Stars.powerOpen(ctx, natya, opened))

        // an active user away for 45 days still gets all 45 days: the cap is for the first gift only
        prefs.edit().clear().putInt("total", 50).putString("gift_day", day.minusDays(45).toString()).commit()
        assertTrue(Stars.dailyCheck(ctx, day, installedAt = day.minusDays(400)))
        assertEquals(50 + 450, Stars.total(ctx))
        assertFalse("still one gift a day", Stars.dailyCheck(ctx, day))
        assertEquals(500, Stars.total(ctx))
    }

    @Test fun aFriendWatchingEarnsAtMostFiveADay() {
        val day = java.time.LocalDate.of(2026, 12, 27)
        var l = StarRules.Ledger()
        for (f in listOf("a", "b", "c", "d", "e", "f", "g")) l = StarRules.friendWatched(l, f, day).first
        assertEquals(5, l.total)
        assertEquals(1, StarRules.friendDay(l, "a", day).second)
    }

    @Test fun guestStarsTravelInThePowerField() {
        assertEquals("g__natya__rain", GuestPower.encode("natya", "rain"))
        assertEquals("natya" to "rain", GuestPower.decode("g__natya__rain"))
        assertEquals(null, GuestPower.decode("rain"))
        assertEquals(null, GuestPower.encode("natya", "x".repeat(40)))
        val natya = CharacterRegistry.byId("natya")!!
        val pw = VisitPowerShow.sendable(natya).first()
        val m = VisitMessage(5, "anu", "monkey", "✨ Superpower", VisitKind.POWER, power = GuestPower.encode(natya.id, pw.id))
        assertEquals(natya.id, m.guestId)
        assertEquals(pw.id, VisitPowerShow.of(m)?.power?.id)
        assertFalse(m.hasUnknownPower)
        assertEquals("${natya.name}: ${pw.title}", m.surpriseTitle())
        val unknown = m.copy(power = "g__someone_new__dance")
        assertTrue(unknown.hasUnknownPower)
        assertEquals("Update PopPal to see this surprise", unknown.updateHint())
        // most guest powers fit the server's 40-character field; the ones that don't are simply not offered
        val all = CharacterRegistry.all.flatMap { c -> VisitPowerShow.sendable(c).map { c.id to it.id } }
        val fit = all.count { (c, id) -> GuestPower.encode(c, id) != null }
        assertTrue("$fit of ${all.size} fit", fit >= all.size * 9 / 10)
        assertTrue(characterCards(null, natya, guest = true).all { GuestPower.decode(it.note)?.first == natya.id })
    }

    // ---- previews (best effort: a drawing problem never fails the build) ----

    private fun id(name: String) = CharacterRegistry.byId(name)!!.id

    private fun friends(now: Long) = listOf(
        VisitPeer(VisitProfile("priya", id("natya"), "Priya"), 0, latest = now, streak = 12, streakEndsAt = now + 20 * hour),
        VisitPeer(VisitProfile("karthik", id("zoe"), "Karthik"), 0, latest = now - hour, streak = 5, streakEndsAt = now + 3 * hour),
        VisitPeer(VisitProfile("bala", id("veera"), "Bala", status = VisitStatus.FREE), 2, latest = now - 2 * hour, streak = 30,
            streakEndsAt = now + 20 * hour, unreadPreview = "Game tonight?"),
        VisitPeer(VisitProfile("chottu", id("tara"), "Chottu", status = VisitStatus.SLEEPING), 0, latest = now - 5 * hour, streak = 2,
            streakEndsAt = now + 22 * hour),
        VisitPeer(VisitProfile("anu", id("professor"), "Anu"), 0, latest = now - 7 * hour, streak = 0),
    )

    private fun draw(name: String, content: @Composable () -> Unit) {
        runCatching {
            val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
            a.setContent { MaterialTheme(colorScheme = SettaiDesignTokens.scheme(false)) { content() } }
            val v = a.window.decorView
            val w = 822; val h = 1782
            repeat(3) {
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200))
                v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                v.layout(0, 0, w, h)
            }
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(bmp))
            TestPaths.out("peek/$name").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }.onFailure { println("PREVIEW-FAIL $name: $it") }
    }

    @Composable
    private fun home(part: DayPart, bubble: String?) {
        val now = System.currentTimeMillis()
        Scaffold(topBar = { PopPalTopBar(0, requestCount = 2, bellCount = 1, characterId = id("appu"), {}, {}, {}, {}) },
            bottomBar = { PopPalNavBar(0) {} }) { pad ->
            HomeContent(peers = friends(now), me = VisitProfile("me", id("appu"), "You"), heartStreak = 9, part = part,
                switches = mapOf("priya" to id("natya")), now = now, registered = true, enabled = true, openAi = {},
                changeBrain = null, open = {}, surprise = {}, quickSend = { _, _, _ -> }, setStatus = {}, invite = {},
                safety = {}, showList = {}, modifier = Modifier.fillMaxSize().padding(pad), initialBubble = bubble,
                stars = 32, nextUnlock = "Natya’s Rain dance" to 40, gift = if (part == DayPart.EVENING) 10 else null)
        }
    }

    @Test fun homePreviews() {
        CharacterRegistry.select("appu")
        draw("home-evening.png") { home(DayPart.EVENING, bubble = "bala") }
        draw("home-night.png") { home(DayPart.NIGHT, bubble = null) }
    }

    @Test fun powerCardsPreview() {
        CharacterRegistry.select("natya")
        val natya = CharacterRegistry.current
        val cards = powerCards(null, PowerFace.Mine(natya))
        draw("play-power-cards.png") {
            Scaffold(topBar = { PopPalTopBar(3, 0, 0, natya.id, {}, {}, {}, {}) }, bottomBar = { PopPalNavBar(3) {} }) { pad ->
                Column(Modifier.fillMaxSize().padding(pad).padding(16.dp)) {
                    Text("${natya.name}’s powers", style = MaterialTheme.typography.titleLarge)
                    cards.take(4).forEachIndexed { i, card ->
                        Column(Modifier.padding(vertical = 5.dp)) {
                            PowerCardRow(card, enabled = true, known = i != 0, justSent = if (i == 1) "Sent to 3 friends!" else null,
                                preview = {}, send = {})
                        }
                    }
                }
            }
        }
    }

    @Test fun lockedCardsPreview() {
        CharacterRegistry.select("natya")
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        ctx.getSharedPreferences("settai_stars", 0).edit().clear().putInt("total", 7).putBoolean("how_seen", true).commit()
        val natya = CharacterRegistry.current
        assertTrue("the first power plays and sends from day one", Stars.powerSends(ctx, natya, Stars.freePower(natya)!!))
        assertFalse("later powers wait for their stars", Stars.powerSends(ctx, natya, Stars.powersOf(natya).last()))
        val cards = characterCards(ctx, natya)
        draw("play-locked-cards.png") {
            Scaffold(topBar = { PopPalTopBar(3, 0, 0, natya.id, {}, {}, {}, {}) }, bottomBar = { PopPalNavBar(3) {} }) { pad ->
                Column(Modifier.fillMaxSize().padding(pad).padding(16.dp)) {
                    Text("${natya.name}’s powers", style = MaterialTheme.typography.titleLarge)
                    cards.take(4).forEach { card ->
                        Column(Modifier.padding(vertical = 5.dp)) { PowerCardRow(card, enabled = true, known = true, preview = {}, send = {}) }
                    }
                }
            }
        }
    }

    @Test fun playPreview() {
        CharacterRegistry.select("natya")
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        ctx.getSharedPreferences("settai_stars", 0).edit().putString("launch", "monkey").putInt("total", 12).commit()
        PlayRecent.add(ctx, RecentPower(VisitKind.DRAGON_FIRE, "", "🔥 Dragon fire"))
        PlayRecent.add(ctx, RecentPower(VisitKind.CRACK, "", "⚡ Screen crack"))
        val recent = PlayRecent.read(ctx)
        draw("play-powers.png") {
            Scaffold(topBar = { PopPalTopBar(3, 0, 0, id("natya"), {}, {}, {}, {}) }, bottomBar = { PopPalNavBar(3) {} }) { pad ->
                Column(Modifier.fillMaxSize().padding(pad)) {
                    ScrollableTabRow(selectedTabIndex = 0, edgePadding = 12.dp) {
                        playTabs.forEachIndexed { i, t -> Tab(selected = i == 0, onClick = {}, text = { Text(t) }) }
                    }
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                        PlayPowersTab(CharacterRegistry.current, recent, enabled = true, preview = { _, _ -> }, send = {})
                    }
                }
            }
        }
    }
}
