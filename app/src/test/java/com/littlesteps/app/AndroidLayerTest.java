package com.littlesteps.app;

import static org.junit.Assert.*;

import android.app.NotificationManager;
import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import com.littlesteps.core.api.ApiRouter;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.SQLiteMode;
import org.robolectric.shadows.ShadowNotificationManager;

/**
 * Runs the Android layer on the real Android framework (Robolectric): the activity starts,
 * the on-device SQLite database is created and seeded through AndroidDb, the JavaScript bridge
 * reaches the service layer, and the notification outbox becomes Android notifications.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {26, 34})
@SQLiteMode(SQLiteMode.Mode.LEGACY)
public class AndroidLayerTest {

    private static JSONObject call(ApiRouter api, String m, String args) throws Exception { return new JSONObject(api.call(m, args)); }

    @Test public void activityStartsAndAndroidSqliteRunsTheRules() throws Exception {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        assertNotNull(activity);
        Context ctx = ApplicationProvider.getApplicationContext();
        ApiRouter api = LittleStepsApp.router(ctx);

        JSONObject st = call(api, "state", "{}");
        assertTrue(st.toString(), st.getBoolean("ok"));
        assertEquals(6, st.getJSONObject("data").getJSONArray("accounts").length());

        assertTrue(call(api, "auth.login", "{\"userId\":1}").getBoolean("ok"));
        JSONObject wrong = call(api, "checkin.checkIn", "{\"childId\":1,\"method\":\"PIN\",\"pin\":\"0000\"}");
        assertFalse(wrong.getBoolean("ok"));
        assertTrue(wrong.getJSONObject("error").getString("message").contains("2 tries left"));
        assertTrue(call(api, "checkin.checkIn", "{\"childId\":1,\"method\":\"PIN\",\"pin\":\"2468\"}").getBoolean("ok"));

        assertTrue(call(api, "auth.login", "{\"userId\":3}").getBoolean("ok"));
        assertTrue(call(api, "checkin.confirm", "{\"childId\":1}").getBoolean("ok"));
        JSONObject teacher = call(api, "state", "{}").getJSONObject("data");
        assertEquals(10, teacher.getInt("inRoom"));

        // blocked pick-up keeps its alert even though the request is refused (separate transaction)
        assertTrue(call(api, "auth.login", "{\"userId\":1}").getBoolean("ok"));
        assertEquals("BLOCKED", call(api, "pickup.request", "{\"childId\":1,\"key\":\"g:3\",\"method\":\"QR\"}").getJSONObject("error").getString("code"));
        assertTrue(call(api, "auth.login", "{\"userId\":6}").getBoolean("ok"));
        String alerts = call(api, "state", "{}").getJSONObject("data").getJSONArray("alerts").toString();
        assertTrue(alerts, alerts.contains("Unauthorized pick-up attempt"));

        // notifications from the service layer reach the Android NotificationManager
        // (on Android 13+ the user grants POST_NOTIFICATIONS at the first-launch prompt)
        Shadows.shadowOf((android.app.Application) ctx).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS);
        assertTrue(call(api, "auth.login", "{\"userId\":3}").getBoolean("ok"));
        assertTrue(call(api, "incident.file", "{\"childId\":2,\"time\":\"00:00\",\"location\":\"Classroom\",\"desc\":\"Bumped knee\",\"treat\":\"Ice pack\",\"wit\":\"None\"}").getBoolean("ok"));
        ((LittleStepsApp) ctx).deliver();
        ShadowNotificationManager nm = Shadows.shadowOf((NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE));
        assertTrue("notifications posted: " + nm.size(), nm.size() >= 3);

        // full reset works on Android SQLite too
        assertTrue(call(api, "demo.reset", "{}").getBoolean("ok"));
    }

    /** Turkish turns "i" into a dotless "ı" when upper/lower-casing, and Arabic formats digits as ١٢٣. */
    @Test public void worksWhenThePhoneIsSetToTurkishOrArabic() throws Exception {
        java.util.Locale before = java.util.Locale.getDefault();
        try {
            for (String lang : new String[]{"tr", "ar"}) {
                java.util.Locale.setDefault(new java.util.Locale(lang));
                ApiRouter api = new ApiRouter(new AndroidDb(ApplicationProvider.getApplicationContext()));
                JSONObject reset = call(api, "demo.reset", "{}");
                assertTrue(lang + " " + reset, reset.getBoolean("ok"));
                assertTrue(call(api, "auth.login", "{\"userId\":6}").getBoolean("ok"));
                JSONObject me = call(api, "state", "{}").getJSONObject("data").getJSONObject("me");
                assertEquals(lang, "director", me.getString("role"));
                assertTrue(call(api, "auth.login", "{\"userId\":1}").getBoolean("ok"));
                JSONObject add = call(api, "pickup.add", "{\"childId\":1,\"name\":\"Lia Ivanova\",\"rel\":\"Nanny\",\"phone\":\"3105550123\",\"photo\":true}");
                assertTrue(lang + " " + add, add.getBoolean("ok"));
                assertTrue(call(api, "checkin.checkIn", "{\"childId\":1,\"method\":\"PIN\",\"pin\":\"2468\"}").getBoolean("ok"));
            }
        } finally {
            java.util.Locale.setDefault(before);
        }
    }
}
