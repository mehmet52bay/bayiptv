package com.bayiptv.app

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@ConscryptMode(ConscryptMode.Mode.OFF)
class AppSmokeTest {
    private val m3u = """
        #EXTM3U url-tvg="http://example.com/epg.xml"
        #EXTINF:-1 tvg-id="news.tr" tvg-logo="http://example.com/a.png" group-title="Haber",Haber, Bir
        http://example.com/live/u/p/1.ts
        #EXTINF:-1 group-title="Yetişkin",Gece Kanalı
        http://example.com/live/u/p/2.ts
        #EXTINF:-1 group-title="Filmler",Büyük Film
        http://example.com/movie/u/p/3.mkv
        #EXTINF:-1 group-title="Diziler",Dizi S01E02
        http://example.com/series/u/p/4.mp4
        #EXTINF:-1,Etiketsiz
        http://example.com/stream.m3u8
        #EXTINF:-1,Tekrar
        http://example.com/stream.m3u8
    """.trimIndent()

    private fun texts(view: View, out: MutableList<String> = ArrayList()): List<String> {
        if (view is TextView) out += view.text.toString()
        if (view is ViewGroup) for (i in 0 until view.childCount) texts(view.getChildAt(i), out)
        return out
    }

    private fun root(act: android.app.Activity): View = act.findViewById(android.R.id.content)

    private fun seed(): Store {
        val store = Store.get(ApplicationProvider.getApplicationContext())
        store.profiles().forEach { store.deleteProfile(it.id) }
        store.setPin(null)
        val parsed = M3uParser.parse(m3u.reader().buffered())
        val p = Profile("p1", "Test Profil", Profile.M3U, url = "http://example.com/list.m3u")
        store.saveProfile(p)
        store.saveLibrary(p.id, parsed.items)
        Session.clear()
        Session.unlocked = false
        return store
    }

    private fun idle() {
        Thread.sleep(400)
        ShadowLooper.idleMainLooper()
    }

    @Test
    fun parserReadsNamesGroupsTypesAndEpg() {
        val parsed = M3uParser.parse(m3u.reader().buffered())
        assertEquals("http://example.com/epg.xml", parsed.epg)
        assertEquals(5, parsed.items.size)
        assertEquals("Haber, Bir", parsed.items[0].name)
        assertEquals("Haber", parsed.items[0].group)
        assertEquals("news.tr", parsed.items[0].tvgId)
        assertEquals(listOf(Item.LIVE, Item.LIVE, Item.MOVIE, Item.SERIES, Item.LIVE), parsed.items.map { it.type })
        assertEquals("Etiketsiz", parsed.items[4].name)
    }

    @Test
    fun storeKeepsLibraryFavoritesHistoryAndPin() {
        val store = seed()
        val items = store.loadLibrary("p1")
        assertEquals(5, items.size)
        assertEquals("Haber, Bir", items[0].name)
        assertTrue(store.toggleFavorite(items[0].key))
        assertTrue(items[0].key in store.favorites())
        assertFalse(store.toggleFavorite(items[0].key))
        store.record(items[2], 60_000, 600_000)
        assertTrue(store.progressOf(items[2].key)!!.resumable)
        store.setPin("1234")
        assertTrue(store.checkPin("1234"))
        assertFalse(store.checkPin("0000"))
        store.setLockedGroups(setOf("Yetişkin"))
        Session.set("p1", items, store)
        assertTrue(Session.visible.none { it.group == "Yetişkin" })
        Session.unlocked = true
        Session.refresh(store)
        assertEquals(5, Session.visible.size)
        store.setPin(null)
        store.deleteProfile("p1")
        assertNull(store.active())
    }

    @Test
    fun onboardingShownWithoutProfile() {
        val store = Store.get(ApplicationProvider.getApplicationContext())
        store.profiles().forEach { store.deleteProfile(it.id) }
        Session.clear()
        ActivityScenario.launch(MainActivity::class.java).use { sc ->
            sc.onActivity { act ->
                val all = texts(root(act))
                assertTrue(all.contains(act.getString(R.string.src_xtream)))
                assertTrue(all.contains(act.getString(R.string.src_code)))
                act.show(MainActivity.SETTINGS)
                assertTrue(texts(root(act)).contains(act.getString(R.string.add_source)))
            }
        }
    }

    @Test
    fun allSectionsRenderWithLibrary() {
        val store = seed()
        ActivityScenario.launch(MainActivity::class.java).use { sc ->
            idle()
            sc.onActivity { act ->
                assertEquals(5, Session.items.size)
                assertTrue(texts(root(act)).any { it == act.getString(R.string.hero_counts, 3, 1, 1) })
                for (s in listOf(Item.LIVE, Item.MOVIE, Item.SERIES, MainActivity.FAV, MainActivity.SETTINGS, MainActivity.HOME)) act.show(s)
                act.show(Item.LIVE)
                val grid = findRecycler(root(act))
                assertNotNull(grid)
                assertEquals(3, grid!!.adapter!!.itemCount)
                store.toggleFavorite(Session.items[0].key)
                act.show(MainActivity.FAV)
                assertEquals(1, findRecycler(root(act))!!.adapter!!.itemCount)
                act.itemMenu(Session.items[0])
                store.setPin("4321")
                store.setLockedGroups(setOf("Yetişkin"))
                Session.refresh(store)
                act.show(Item.LIVE)
                assertEquals(2, findRecycler(root(act))!!.adapter!!.itemCount)
                store.setPin(null)
                act.open(Session.visible.filter { it.type == Item.LIVE }, 0)
                val next = shadowOf(act).nextStartedActivity
                assertEquals(PlayerActivity::class.java.name, next.component!!.className)
            }
        }
    }

    private fun findRecycler(view: View): RecyclerView? {
        if (view is RecyclerView) return view
        if (view is ViewGroup) for (i in 0 until view.childCount) findRecycler(view.getChildAt(i))?.let { return it }
        return null
    }

    @Test
    fun playerAndMultiViewOpen() {
        seed()
        val store = Store.get(ApplicationProvider.getApplicationContext())
        Session.set("p1", store.loadLibrary("p1"), store)
        Session.playlist = Session.visible.filter { it.type == Item.LIVE }
        val intent = android.content.Intent(ApplicationProvider.getApplicationContext(), PlayerActivity::class.java).putExtra(PlayerActivity.EXTRA_INDEX, 0)
        ActivityScenario.launch<PlayerActivity>(intent).use { sc ->
            sc.onActivity { act ->
                assertTrue(texts(root(act)).contains("Haber, Bir"))
                act.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_CHANNEL_UP))
                assertTrue(texts(root(act)).contains("Gece Kanalı"))
            }
        }
        assertEquals("Gece Kanalı", store.history().first().item.name)
        ActivityScenario.launch(MultiViewActivity::class.java).use { sc ->
            sc.onActivity { act -> assertTrue(texts(root(act)).count { it == act.getString(R.string.multi_pick) } == 2) }
        }
    }

    @Test
    fun guideShowsEmptyStateThenProgrammeGrid() {
        seed()
        ActivityScenario.launch(MainActivity::class.java).use { sc ->
            idle()
            sc.onActivity { act ->
                Epg.put(emptyMap())
                act.show(MainActivity.GUIDE)
                assertTrue(texts(root(act)).contains(act.getString(R.string.guide_no_data)))
                val now = System.currentTimeMillis()
                Epg.put(mapOf("news.tr" to listOf(Program(now - 600_000, now + 1800_000, "Ana Haber"), Program(now + 1800_000, now + 5400_000, "Spor Saati"))))
                act.show(MainActivity.GUIDE)
                val rows = findRecycler(root(act))!!
                assertEquals(1, rows.adapter!!.itemCount)
                rows.measure(View.MeasureSpec.makeMeasureSpec(4000, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY))
                rows.layout(0, 0, 4000, 600)
                val all = texts(rows)
                assertTrue(all.containsAll(listOf("Haber, Bir", "Ana Haber", "Spor Saati")))
                Epg.put(emptyMap())
            }
        }
    }

    @Test
    fun largeLibrarySearchFiltersInBackground() {
        val store = seed()
        val big = (1..6000).map { Item("Kanal $it", "http://example.com/live/u/p/$it.ts", "Genel") }
        store.saveLibrary("p1", big)
        ActivityScenario.launch(MainActivity::class.java).use { sc ->
            idle()
            sc.onActivity { act -> act.show(Item.LIVE) }
            ShadowLooper.idleMainLooper(300, java.util.concurrent.TimeUnit.MILLISECONDS)
            idle()
            sc.onActivity { act ->
                assertEquals(6000, findRecycler(root(act))!!.adapter!!.itemCount)
                findEdit(root(act))!!.setText("Kanal 5999")
            }
            ShadowLooper.idleMainLooper(300, java.util.concurrent.TimeUnit.MILLISECONDS)
            idle()
            sc.onActivity { act -> assertEquals(1, findRecycler(root(act))!!.adapter!!.itemCount) }
        }
    }

    private fun findEdit(view: View): android.widget.EditText? {
        if (view is android.widget.EditText) return view
        if (view is ViewGroup) for (i in 0 until view.childCount) findEdit(view.getChildAt(i))?.let { return it }
        return null
    }
}
