package com.combo.monkeycompanion.visits

import com.combo.monkeycompanion.character.CustomCharacter
import com.combo.monkeycompanion.character.CustomCompanionSpec
import com.combo.monkeycompanion.character.HairStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** v10.123.1: a friend request from someone with a made character showed Pogo, because the public look has no name. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class RequestLookTest {
    // what the friend server's public profile sends: the drawing only, no name or id
    private val publicLook = """{"facePortraitBase64":"","skinColor":-3830168,"hairColor":-14936556,"hairStyle":"long_wavy","gender":"female","glasses":true}"""

    @Test fun aMadeCharacterOnARequestIsDrawnAsItselfNotPogo() {
        val sender = VisitProfile("maya", "monkey", "Maya", appearance = publicLook)
        val drawn = sender.renderCharacter()
        assertTrue("drawn as ${drawn.id}", drawn is CustomCharacter)
        val spec = (drawn as CustomCharacter).spec
        assertEquals(HairStyle.of("long_wavy"), spec.hairStyle)
        assertTrue(spec.glasses)
        assertEquals(-3830168, spec.skinColor)
        assertTrue(characterName(sender) != "Pogo")
    }

    @Test fun aFullLookKeepsItsOwnNameAndId() {
        val full = CustomCompanionSpec(id = "custom_7", name = "Mani").toJson()
        assertEquals(full, visitLookJson(full))
        val friend = VisitProfile("mani", "monkey", "Mani", appearance = full)
        assertEquals("Mani", characterName(friend))
        assertEquals("custom_7", friend.renderCharacter().id)
    }

    @Test fun ordinaryCharactersAndEmptyLooksStayAsTheyWere() {
        assertEquals("natya", VisitProfile("anu", "natya").renderCharacter().id)
        assertEquals("Pogo", characterName(VisitProfile("ravi", "monkey")))
        assertEquals("""{"name":"Buddy","id":"custom_friend"}""", visitLookJson("{}"))
    }
}
