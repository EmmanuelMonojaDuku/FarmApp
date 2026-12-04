package com.example.ui.publicsite

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class SiteModule(val key: String, val icon: String, val name: String, val summary: String, val capabilities: List<String>)
data class Titled(val title: String, val body: String)
data class LegalSection(val heading: String, val paragraphs: List<String>, val bullets: List<String>)
data class LegalDoc(val title: String, val summary: String, val sections: List<LegalSection>)
data class Faq(val group: String, val q: String, val a: String)
data class SiteConfig(
    val brand: String, val tagline: String, val supportEmail: String, val privacyEmail: String, val phone: String,
    val location: String, val operatorName: String, val androidLink: String, val social: Map<String, String>, val legalUpdated: String
)
data class AboutContent(
    val intro: String, val background: String, val mission: String, val vision: String, val values: List<Titled>,
    val problem: String, val operations: List<Titled>, val audience: List<String>
)

/**
 * Public-site copy, loaded from assets/site.json, which is the same file the website uses (content/site.json),
 * so the app and the website can never disagree. Blank config values are placeholders and are never shown as facts.
 */
class PublicContent private constructor(private val root: JSONObject) {
    private fun JSONArray.strings() = List(length()) { getString(it) }
    private fun <T> JSONArray.mapObjects(f: (JSONObject) -> T) = List(length()) { f(getJSONObject(it)) }
    private fun JSONObject.titled() = Titled(getString("title"), getString("body"))

    val config: SiteConfig = root.getJSONObject("config").let { c ->
        val social = c.getJSONObject("social")
        SiteConfig(
            c.getString("brand"), c.getString("tagline"), c.optString("supportEmail"), c.optString("privacyEmail"), c.optString("phone"),
            c.optString("location"), c.optString("operatorName"), c.getJSONObject("appLinks").optString("android"),
            social.keys().asSequence().associateWith { social.optString(it) }.filterValues { it.isNotBlank() }, c.getString("legalUpdated")
        )
    }
    val heroTitle: String = root.getJSONObject("hero").getString("title")
    val heroDescription: String = root.getJSONObject("hero").getString("description")
    val heroValue: String = root.getJSONObject("hero").getString("value")
    val modules = root.getJSONArray("modules").mapObjects { SiteModule(it.getString("key"), it.getString("icon"), it.getString("name"), it.getString("summary"), it.getJSONArray("capabilities").strings()) }
    val steps = root.getJSONArray("steps").mapObjects { it.titled() }
    val benefits = root.getJSONArray("benefits").strings()
    val about = root.getJSONObject("about").let { a ->
        AboutContent(a.getString("intro"), a.getString("background"), a.getString("mission"), a.getString("vision"), a.getJSONArray("values").mapObjects { it.titled() },
            a.getString("problem"), a.getJSONArray("operations").mapObjects { it.titled() }, a.getJSONArray("audience").strings())
    }
    val faqs = root.getJSONArray("faqs").mapObjects { Faq(it.getString("group"), it.getString("q"), it.getString("a")) }
    private fun legalDoc(key: String) = root.getJSONObject("legal").getJSONObject(key).let { d ->
        LegalDoc(d.getString("title"), d.getString("summary"), d.getJSONArray("sections").mapObjects { s ->
            LegalSection(s.getString("heading"), s.getJSONArray("paragraphs").strings(), s.optJSONArray("bullets")?.strings().orEmpty())
        })
    }
    val privacy = legalDoc("privacy")
    val terms = legalDoc("terms")
    val cookies = legalDoc("cookies")

    companion object {
        fun parse(json: String) = PublicContent(JSONObject(json))
        @Volatile private var cached: PublicContent? = null
        fun load(context: Context): PublicContent = cached ?: synchronized(this) {
            cached ?: parse(context.applicationContext.assets.open("site.json").bufferedReader(Charsets.UTF_8).use { it.readText() }).also { cached = it }
        }
    }
}
