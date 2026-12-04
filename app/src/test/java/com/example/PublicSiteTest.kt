package com.example

import com.example.ui.publicsite.ContactForm
import com.example.ui.publicsite.ContactInput
import com.example.ui.publicsite.PublicContent
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PublicSiteTest {
    // The shared copy file, exactly as the app bundles it (assets srcDir ../content) and the website imports it.
    private val content by lazy { PublicContent.parse(File("../content/site.json").readText()) }

    private val valid = ContactInput("Amina", "amina@example.com", "Question", "Hello, how do I add a farm?")

    @Test fun `contact form accepts a valid message`() = assertTrue(ContactForm.validate(valid).isEmpty())

    @Test fun `contact form reports every missing field`() {
        assertEquals(setOf("name", "email", "subject", "message"), ContactForm.validate(ContactInput()).keys)
    }

    @Test fun `contact form rejects bad email and short or long message`() {
        assertTrue("email" in ContactForm.validate(valid.copy(email = "not-an-email")))
        assertTrue("message" in ContactForm.validate(valid.copy(message = "short")))
        assertTrue("message" in ContactForm.validate(valid.copy(message = "x".repeat(ContactForm.MESSAGE_MAX + 1))))
        assertTrue("name" in ContactForm.validate(valid.copy(name = "n".repeat(ContactForm.NAME_MAX + 1))))
    }

    @Test fun `contact cooldown counts down and then clears`() {
        assertEquals(0L, ContactForm.cooldownRemaining(null, 1_000))
        assertEquals(50_000L, ContactForm.cooldownRemaining(1_000, 11_000))
        assertEquals(0L, ContactForm.cooldownRemaining(1_000, 1_000 + ContactForm.COOLDOWN_MS))
    }

    @Test fun `shared content has all twelve modules and the legal pages`() {
        assertEquals(12, content.modules.size)
        assertEquals(6, content.steps.size)
        assertTrue(content.faqs.isNotEmpty())
        listOf(content.privacy, content.terms, content.cookies).forEach { assertTrue(it.sections.isNotEmpty()) }
        assertEquals("One platform. Every farm. Smarter farming.", content.config.tagline)
    }

    @Test fun `placeholder contact details are not invented`() {
        val c = content.config
        assertFalse(c.supportEmail.contains("@") && c.supportEmail.endsWith("example.com"))
        assertTrue(c.social.values.all { it.startsWith("https://") })
    }

    @Test fun `content makes no unsupported compliance or certification claims`() {
        val all = File("../content/site.json").readText().lowercase()
        listOf("iso 27001", "soc 2", "gdpr compliant", "hipaa", "pci dss", "bank-grade", "military-grade").forEach {
            assertFalse("unsupported claim: $it", all.contains(it))
        }
    }
}
