package com.foodconnect.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.foodconnect.app.utils.DateUtil;
import com.google.firebase.Timestamp;

import org.junit.Test;

import java.util.Date;
import java.util.concurrent.TimeUnit;

/**
 * Unit tests for DateUtil expiry checks, relative timestamps, and countdown labels.
 */
public class DateUtilTest {

    @Test
    public void isExpired_pastTimestamp_returnsTrue() {
        long pastMs = System.currentTimeMillis() - TimeUnit.MINUTES.toMillis(5);
        Timestamp past = new Timestamp(new Date(pastMs));
        assertTrue(DateUtil.isExpired(past));
    }

    @Test
    public void isExpired_futureTimestamp_returnsFalse() {
        long futureMs = System.currentTimeMillis() + TimeUnit.HOURS.toMillis(2);
        Timestamp future = new Timestamp(new Date(futureMs));
        assertFalse(DateUtil.isExpired(future));
    }

    @Test
    public void isExpired_nullTimestamp_returnsFalse() {
        assertFalse(DateUtil.isExpired(null));
    }

    @Test
    public void formatMillis_zeroOrNegative_returnsEmpty() {
        assertEquals("", DateUtil.formatMillis(0L));
        assertEquals("", DateUtil.formatMillis(-100L));
        assertEquals("", DateUtil.formatTimestamp(null));
    }

    @Test
    public void getRemainingTimeLabel_handlesExpiredAndFuture() {
        Timestamp past = new Timestamp(new Date(System.currentTimeMillis() - 10_000L));
        assertEquals("Expired", DateUtil.getRemainingTimeLabel(past));

        Timestamp twoHoursLater = new Timestamp(
                new Date(System.currentTimeMillis() + TimeUnit.HOURS.toMillis(2) + TimeUnit.MINUTES.toMillis(15))
        );
        String label = DateUtil.getRemainingTimeLabel(twoHoursLater);
        assertTrue(label.endsWith("left"));
        assertTrue(label.contains("h"));
    }

    @Test
    public void getRelativeTimeAgo_recentAndHours() {
        Timestamp now = new Timestamp(new Date(System.currentTimeMillis() - 5_000L));
        assertEquals("Just now", DateUtil.getRelativeTimeAgo(now));

        Timestamp threeHoursAgo = new Timestamp(new Date(System.currentTimeMillis() - TimeUnit.HOURS.toMillis(3)));
        assertEquals("3h ago", DateUtil.getRelativeTimeAgo(threeHoursAgo));
    }
}
