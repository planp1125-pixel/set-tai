package com.combo.monkeycompanion.v10393

import androidx.test.core.app.ApplicationProvider
import com.combo.monkeycompanion.agent.QuickChip
import com.combo.monkeycompanion.ai.ChatHub
import com.combo.monkeycompanion.brain.Distribution
import com.combo.monkeycompanion.brain.LongPressMenu
import com.combo.monkeycompanion.powers.CapGroup
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** v10.39.3: the Play build offers no screen agent anywhere (menu, chips, switches, AI tools). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlayBuildTest {
    private val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
    @After fun after() { Distribution.screenAgent = true; Distribution.aiFeatures = true; Distribution.offGroups = emptySet(); Distribution.offPerms = emptySet()
        Distribution.cloudBrain = true; Distribution.notifReader = true }

    /** v10.97.24: Play build: no cloud brain whatever is picked or saved, no notification reader in the menu. */
    @Test fun playBuildHasOnlyTheOnDeviceBrainAndNoNotificationReader() {
        ChatHub.init(ctx)
        Distribution.cloudBrain = false; Distribution.notifReader = false
        ChatHub.chooseBrain(ChatHub.BrainChoice.CLOUD)
        org.junit.Assert.assertEquals(ChatHub.BrainChoice.NONE, ChatHub.brainChoice())
        assertFalse(ChatHub.onCloud()); assertFalse(ChatHub.chatGptOffered())
        ChatHub.chooseBrain(ChatHub.BrainChoice.OFFLINE)
        org.junit.Assert.assertEquals(ChatHub.BrainChoice.OFFLINE, ChatHub.brainChoice())
        assertFalse("missed" in LongPressMenu.groupItems("g_access"))
        val ring = LongPressMenu.layout(LongPressMenu.defaults(), emptyList(), emptyList(), false)
        assertFalse("missed" in ring.main + ring.more)
        ChatHub.chooseBrain(ChatHub.BrainChoice.NONE)
    }

    /** v10.97.21: Play build: silent / brightness are refused honestly; media volume and the torch still work. */
    @Test fun playBuildSaysWhatItCannotDoAndKeepsTheTorch() {
        ChatHub.init(ctx)
        Distribution.offGroups = setOf("VOICE", "DOCTOR", "PIM")
        Distribution.offPerms = setOf("WRITE_SETTINGS", "NOTIF_POLICY", "USAGE_STATS", "CALENDAR", "CONTACTS", "MIC")
        val pp = com.combo.monkeycompanion.powers.PhonePowers(ctx, ChatHub.settings, {})
        for (typed in listOf("put my phone on silent", "brightness up")) {
            val cmd = com.combo.monkeycompanion.powers.PhoneCommands.parse(typed)
            if (cmd != null) org.junit.Assert.assertEquals(typed, Distribution.NOT_IN_THIS_VERSION, pp.handle(cmd).say)
        }
        val torch = pp.handle(com.combo.monkeycompanion.powers.Invocation("set_torch", mapOf("on" to true)))
        assertFalse("torch is not refused", torch.say == Distribution.NOT_IN_THIS_VERSION)
        val ids = com.combo.monkeycompanion.powers.Capabilities.enabled(ChatHub.settings).map { it.id }
        assertTrue("set_torch" in ids); assertTrue("set_volume" in ids)
        assertFalse("set_ringer" in ids); assertFalse("set_dnd" in ids); assertFalse("set_brightness" in ids)
        val tags = pp.tagHelp()
        assertTrue("[torch" in tags); assertFalse("[brightness" in tags); assertFalse("[ringer" in tags)
        val prompt = com.combo.monkeycompanion.ai.Persona.powerTagsPrompt()
        assertFalse(prompt, "brightness" in prompt || "Do Not Disturb" in prompt || "[ringer" in prompt)
    }

    /** v10.97.20: the first Play release has no AI phone powers whose permissions it leaves out, and no push-to-talk. */
    @Test fun playBuildHidesTheAiPowersItHasNoPermissionFor() {
        ChatHub.init(ctx)
        for (g in listOf(CapGroup.SOUND, CapGroup.DISPLAY, CapGroup.VOICE, CapGroup.DOCTOR, CapGroup.PIM)) ChatHub.settings.setGroupEnabled(g, true)
        Distribution.aiFeatures = false
        Distribution.offGroups = setOf("SOUND", "DISPLAY", "VOICE", "DOCTOR", "PIM")
        for (g in listOf(CapGroup.SOUND, CapGroup.DISPLAY, CapGroup.VOICE, CapGroup.DOCTOR, CapGroup.PIM))
            assertFalse("$g is never offered", ChatHub.settings.groupEnabled(g))
        assertFalse("talk" in LongPressMenu.groupItems("g_access"))
        assertTrue("missed" in LongPressMenu.groupItems("g_access"))
        val ring = LongPressMenu.layout(LongPressMenu.defaults(), emptyList(), emptyList(), false)
        assertFalse("talk" in ring.main + ring.more)
    }

    @Test fun fullBuildOffersTheScreenAgent() {
        Distribution.screenAgent = true
        assertTrue(QuickChip.STANDARD.any { it.id == "screen" })
        assertTrue("screen" in LongPressMenu.groupItems("g_access"))
    }

    @Test fun playBuildHidesEveryScreenAgentEntry() {
        ChatHub.init(ctx)
        ChatHub.settings.setGroupEnabled(CapGroup.SCREEN, true)
        Distribution.screenAgent = false
        assertTrue(QuickChip.STANDARD.none { it.id in Distribution.SCREEN_ITEMS })
        assertTrue(QuickChip.STANDARD.any { it.id == "think" })
        assertFalse("screen" in LongPressMenu.groupItems("g_access"))
        assertTrue("chat" in LongPressMenu.groupItems("g_access"))
        val ring = LongPressMenu.layout(LongPressMenu.defaults(), emptyList(), emptyList(), false)
        assertFalse("screen" in ring.main + ring.more)
        assertFalse("AI tools never get the screen group", ChatHub.settings.groupEnabled(CapGroup.SCREEN))
        ChatHub.settings.setGroupEnabled(CapGroup.SCREEN, false)
    }
}
