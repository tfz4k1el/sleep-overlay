package dev.sleepoverlay;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class OverlayLayoutTest {

    @Test
    public void fillScalesProportionallyAndCenters() {
        OverlayLayout.Bounds r = OverlayLayout.computeBounds(930, 1691, 758, 1024, OverlayLayout.FitMode.FILL);
        assertEquals(0f, r.left, 0.5f);
        assertEquals(758f, r.right, 0.5f);
        float expectedH = 1691f * (758f / 930f);
        assertEquals((1024f - expectedH) / 2f, r.top, 0.5f);
        assertEquals(expectedH, r.height(), 0.5f);
    }

    @Test
    public void fitStaysInsideScreen() {
        OverlayLayout.Bounds r = OverlayLayout.computeBounds(930, 1691, 758, 1024, OverlayLayout.FitMode.FIT);
        assertEquals(0f, r.top, 0.5f);
        assertEquals(1024f, r.bottom, 0.5f);
        float expectedW = 930f * (1024f / 1691f);
        assertEquals((758f - expectedW) / 2f, r.left, 0.5f);
        assertEquals(expectedW, r.width(), 0.5f);
    }

    @Test
    public void centerKeepsNativeSize() {
        OverlayLayout.Bounds r = OverlayLayout.computeBounds(930, 1691, 758, 1024, OverlayLayout.FitMode.CENTER);
        assertEquals(930f, r.width(), 0.01f);
        assertEquals(1691f, r.height(), 0.01f);
        assertEquals((758f - 930f) / 2f, r.left, 0.01f);
        assertEquals((1024f - 1691f) / 2f, r.top, 0.01f);
    }

    @Test
    public void stretchMatchesExactCanvas() {
        OverlayLayout.Bounds r = OverlayLayout.computeBounds(930, 1691, 758, 1024, OverlayLayout.FitMode.STRETCH);
        assertEquals(0f, r.left, 0.01f);
        assertEquals(0f, r.top, 0.01f);
        assertEquals(758f, r.right, 0.01f);
        assertEquals(1024f, r.bottom, 0.01f);
    }
}
