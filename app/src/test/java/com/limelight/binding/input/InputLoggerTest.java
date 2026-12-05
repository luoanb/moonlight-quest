package com.limelight.binding.input;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLog;

import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE)
public class InputLoggerTest {
    @Before
    public void setUp() {
        ShadowLog.clear();
    }

    private List<ShadowLog.LogItem> logs() {
        return ShadowLog.getLogsForTag(InputLogger.TAG);
    }

    @Test
    public void keyEntryLogsAllFields() {
        KeyEvent event = new KeyEvent(1000, 1000, KeyEvent.ACTION_DOWN,
                KeyEvent.KEYCODE_BUTTON_A, 0);

        InputLogger.logEntry(InputLogger.ENTRY_KEY, event, true);

        List<ShadowLog.LogItem> items = logs();
        assertEquals(1, items.size());
        String line = items.get(0).msg;
        assertTrue(line, line.startsWith("entry key dev="));
        assertTrue(line, line.contains("code=96("));
        assertTrue(line, line.contains("action=down"));
        assertTrue(line, line.contains("handled=true"));
    }

    @Test
    public void keyUpLogsUpAction() {
        KeyEvent event = new KeyEvent(1000, 1200, KeyEvent.ACTION_UP,
                KeyEvent.KEYCODE_BUTTON_A, 0);

        InputLogger.logEntry(InputLogger.ENTRY_KEY, event, false);

        String line = logs().get(0).msg;
        assertTrue(line, line.contains("action=up"));
        assertTrue(line, line.contains("handled=false"));
    }

    @Test
    public void touchpadMotionLogsAllFields() {
        MotionEvent event = MotionEvent.obtain(0, 0, MotionEvent.ACTION_MOVE, 12.5f, 7.25f, 0);
        event.setSource(InputDevice.SOURCE_TOUCHPAD);

        InputLogger.logEntry(InputLogger.ENTRY_MOTION, event, true);

        List<ShadowLog.LogItem> items = logs();
        assertEquals(1, items.size());
        String line = items.get(0).msg;
        assertTrue(line, line.startsWith("entry motion dev="));
        assertTrue(line, line.contains("name=-"));
        assertTrue(line, line.contains("src=0x"));
        assertTrue(line, line.contains("action=move"));
        assertTrue(line, line.contains("pointerCount=1"));
        assertTrue(line, line.contains("x=12.500"));
        assertTrue(line, line.contains("y=7.250"));
        assertTrue(line, line.contains("rawX=12.500"));
        assertTrue(line, line.contains("AXIS_VSCROLL=0.000"));
        assertTrue(line, line.contains("AXIS_HSCROLL=0.000"));
        assertTrue(line, line.contains("handled=true"));
    }

    @Test
    public void motionWithoutDeviceStillLogs() {
        MotionEvent event = MotionEvent.obtain(0, 0, MotionEvent.ACTION_HOVER_MOVE, 3f, 4f, 0);

        InputLogger.logEntry(InputLogger.ENTRY_MOTION, event, false);

        List<ShadowLog.LogItem> items = logs();
        assertEquals(1, items.size());
        String line = items.get(0).msg;
        assertTrue(line, line.contains("action=hover_move"));
        assertTrue(line, line.contains("name=-"));
        assertTrue(line, line.contains("handled=false"));
    }

    @Test
    public void dispatchLogsWithoutHandledResult() {
        KeyEvent event = new KeyEvent(1000, 1000, KeyEvent.ACTION_DOWN,
                KeyEvent.KEYCODE_BUTTON_A, 0);

        InputLogger.logDispatch(InputLogger.ENTRY_KEY, event);

        String line = logs().get(0).msg;
        assertTrue(line, line.startsWith("dispatch key dev="));
        assertTrue(line, line.contains("handled=-"));
    }

    @Test
    public void scrollAxesAreLogged() {
        MotionEvent.PointerProperties props = new MotionEvent.PointerProperties();
        props.id = 0;
        props.toolType = MotionEvent.TOOL_TYPE_MOUSE;

        MotionEvent.PointerCoords coords = new MotionEvent.PointerCoords();
        coords.x = 1f;
        coords.y = 1f;
        coords.setAxisValue(MotionEvent.AXIS_VSCROLL, 1.5f);
        coords.setAxisValue(MotionEvent.AXIS_HSCROLL, -2.25f);

        MotionEvent event = MotionEvent.obtain(0, 0, MotionEvent.ACTION_SCROLL, 1,
                new MotionEvent.PointerProperties[]{props},
                new MotionEvent.PointerCoords[]{coords},
                0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0);

        InputLogger.logEntry(InputLogger.ENTRY_MOTION, event, true);

        String line = logs().get(0).msg;
        assertTrue(line, line.contains("action=scroll"));
        assertTrue(line, line.contains("AXIS_VSCROLL=1.500"));
        assertTrue(line, line.contains("AXIS_HSCROLL=-2.250"));
    }

    @Test
    public void sendMouseMoveLogsValues() {
        InputLogger.logSendMouse(InputLogger.SEND_MOVE, 12, -8, 0);

        assertEquals("send mouse action=move v1=12 v2=-8 v3=0", logs().get(0).msg);
    }

    @Test
    public void mouseEmulationStateLogs() {
        InputLogger.logMouseEmulation(true, 2);

        assertEquals("state mouseEmulation=ON controllerIndex=2", logs().get(0).msg);
    }

    @Test
    public void nullEventDoesNotThrowOrLog() {
        InputLogger.logEntry(InputLogger.ENTRY_KEY, null, false);
        InputLogger.logKeyEvent(null, false);

        assertEquals(0, logs().size());
    }

    @Test
    public void unknownMouseActionIsNamed() {
        InputLogger.logSendMouse(99, 0, 0, 0);

        assertTrue(logs().get(0).msg.contains("action=unknown(99)"));
    }
}
