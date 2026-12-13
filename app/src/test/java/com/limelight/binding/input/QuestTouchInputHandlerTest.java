package com.limelight.binding.input;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import com.limelight.nvstream.input.MouseButtonPacket;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.concurrent.TimeUnit;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE)
public class QuestTouchInputHandlerTest {
    private static final int DEVICE_ID = 1048577;

    private RecordingSink sink;
    private QuestTouchInputHandler handler;
    private int touchSlop;

    @Before
    public void setUp() {
        View view = new View(RuntimeEnvironment.getApplication());
        view.layout(0, 0, 1920, 1080);

        touchSlop = ViewConfiguration.get(view.getContext()).getScaledTouchSlop();
        sink = new RecordingSink();
        handler = new QuestTouchInputHandler(sink, view);
    }

    @Test
    public void hoverMovesAbsoluteCursor() {
        MotionEvent event = pointerEvent(MotionEvent.ACTION_HOVER_MOVE, 1, 0,
                InputDevice.SOURCE_TOUCHSCREEN, 0, 100f, 200f);

        assertTrue(handler.handleMotionEvent(event));
        assertEquals(100, sink.lastX);
        assertEquals(200, sink.lastY);
        assertEquals(1920, sink.lastWidth);
        assertEquals(1080, sink.lastHeight);
        assertFalse(sink.leftDown);
    }

    @Test
    public void triggerMapsToImmediateLeftButtonAndDrag() {
        float dragX = 10 + touchSlop + 20;
        MotionEvent down = pointerEvent(MotionEvent.ACTION_DOWN, 1, 0,
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.BUTTON_PRIMARY, 10f, 20f);
        MotionEvent move = pointerEvent(MotionEvent.ACTION_MOVE, 1, 0,
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.BUTTON_PRIMARY, dragX, 20f);
        MotionEvent up = pointerEvent(MotionEvent.ACTION_UP, 1, 0,
                InputDevice.SOURCE_TOUCHSCREEN, 0, dragX, 20f);

        assertTrue(handler.handleMotionEvent(down));
        assertTrue(sink.leftDown);
        assertTrue(handler.handleMotionEvent(move));
        assertEquals(Math.round(dragX), sink.lastX);
        assertTrue(handler.handleMotionEvent(up));
        assertFalse(sink.leftDown);
    }

    @Test
    public void tapWithinTouchSlopKeepsCursorAtPressPoint() {
        float jitter = touchSlop / 3f;
        MotionEvent down = pointerEvent(MotionEvent.ACTION_DOWN, 1, 0,
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.BUTTON_PRIMARY, 100f, 200f);
        MotionEvent move = pointerEvent(MotionEvent.ACTION_MOVE, 1, 0,
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.BUTTON_PRIMARY, 100f + jitter, 200f + jitter);
        MotionEvent up = pointerEvent(MotionEvent.ACTION_UP, 1, 0,
                InputDevice.SOURCE_TOUCHSCREEN, 0, 100f + jitter, 200f + jitter);

        assertTrue(handler.handleMotionEvent(down));
        assertEquals(100, sink.lastX);
        assertTrue(handler.handleMotionEvent(move));
        assertEquals(100, sink.lastX);
        assertEquals(200, sink.lastY);
        assertTrue(handler.handleMotionEvent(up));
        assertFalse(sink.leftDown);
        assertEquals(100, sink.lastX);
    }

    @Test
    public void moveBeyondTouchSlopStartsDrag() {
        float dragX = 100 + touchSlop + 5;
        MotionEvent down = pointerEvent(MotionEvent.ACTION_DOWN, 1, 0,
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.BUTTON_PRIMARY, 100f, 200f);
        MotionEvent move = pointerEvent(MotionEvent.ACTION_MOVE, 1, 0,
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.BUTTON_PRIMARY, dragX, 200f);

        assertTrue(handler.handleMotionEvent(down));
        assertTrue(handler.handleMotionEvent(move));
        assertEquals(Math.round(dragX), sink.lastX);
    }

    @Test
    public void dragKeepsForwardingAfterReturningWithinTouchSlop() {
        float dragX = 100 + touchSlop + 5;
        MotionEvent down = pointerEvent(MotionEvent.ACTION_DOWN, 1, 0,
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.BUTTON_PRIMARY, 100f, 200f);
        MotionEvent drag = pointerEvent(MotionEvent.ACTION_MOVE, 1, 0,
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.BUTTON_PRIMARY, dragX, 200f);
        MotionEvent back = pointerEvent(MotionEvent.ACTION_MOVE, 1, 0,
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.BUTTON_PRIMARY, 101f, 201f);

        assertTrue(handler.handleMotionEvent(down));
        assertTrue(handler.handleMotionEvent(drag));
        assertTrue(handler.handleMotionEvent(back));
        assertEquals(101, sink.lastX);
        assertEquals(201, sink.lastY);
    }

    @Test
    public void hoverMoveDuringPressWithinTouchSlopIsSuppressed() {
        MotionEvent down = pointerEvent(MotionEvent.ACTION_DOWN, 1, 0,
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.BUTTON_PRIMARY, 100f, 200f);
        MotionEvent hover = pointerEvent(MotionEvent.ACTION_HOVER_MOVE, 1, 0,
                InputDevice.SOURCE_TOUCHSCREEN, 0, 101f, 201f);

        assertTrue(handler.handleMotionEvent(down));
        assertTrue(handler.handleMotionEvent(hover));
        assertEquals(100, sink.lastX);
        assertEquals(200, sink.lastY);
    }

    @Test
    public void stickScrollMapsToHighResolutionWheel() {
        MotionEvent event = scrollEvent(0.3f, -0.2f, -1);

        assertTrue(handler.handleMotionEvent(event));
        assertEquals(36, sink.lastVScroll);
        assertEquals(-24, sink.lastHScroll);
    }

    @Test
    public void physicalMouseScrollIsNotConsumed() {
        MotionEvent event = scrollEvent(1f, 0f, 4);

        assertFalse(handler.handleMotionEvent(event));
        assertEquals(0, sink.lastVScroll);
    }

    @Test
    public void gripSecondPointerMapsToMiddleButton() {
        MotionEvent gripDown = pointerEvent(MotionEvent.ACTION_POINTER_DOWN, 2, 1,
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.BUTTON_PRIMARY, 50f, 60f);
        MotionEvent gripUp = pointerEvent(MotionEvent.ACTION_POINTER_UP, 2, 1,
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.BUTTON_PRIMARY, 50f, 60f);

        assertTrue(handler.handleMotionEvent(gripDown));
        assertTrue(sink.middleDown);
        assertTrue(handler.handleMotionEvent(gripUp));
        assertFalse(sink.middleDown);
    }

    @Test
    public void releaseAllLiftsHeldButtons() {
        handler.handleMotionEvent(pointerEvent(MotionEvent.ACTION_DOWN, 1, 0,
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.BUTTON_PRIMARY, 10f, 20f));
        handler.handleMotionEvent(pointerEvent(MotionEvent.ACTION_POINTER_DOWN, 2, 1,
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.BUTTON_PRIMARY, 10f, 20f));

        handler.releaseAll();

        assertFalse(sink.leftDown);
        assertFalse(sink.middleDown);
    }

    @Test
    public void cursorNormalizesStreamViewScreenOffset() {
        View offsetView = new View(RuntimeEnvironment.getApplication()) {
            @Override
            public void getLocationOnScreen(int[] outLocation) {
                outLocation[0] = 81;
                outLocation[1] = 0;
            }
        };
        offsetView.layout(0, 0, 1438, 1080);

        RecordingSink offsetSink = new RecordingSink();
        QuestTouchInputHandler offsetHandler = new QuestTouchInputHandler(offsetSink, offsetView);

        MotionEvent event = pointerEvent(MotionEvent.ACTION_HOVER_MOVE, 1, 0,
                InputDevice.SOURCE_TOUCHSCREEN, 0, 100f, 200f);

        assertTrue(offsetHandler.handleMotionEvent(event));
        assertEquals(19, offsetSink.lastX);
        assertEquals(200, offsetSink.lastY);
        assertEquals(1438, offsetSink.lastWidth);
    }

    @Test
    public void nonQuestPointerIsNotConsumed() {
        MotionEvent event = pointerEvent(MotionEvent.ACTION_MOVE, 1, 0,
                InputDevice.SOURCE_TOUCHPAD, 0, 10f, 20f);

        assertFalse(handler.handleMotionEvent(event));
    }

    @Test
    public void longPressInPlaceSendsRightClick() {
        MotionEvent down = pointerEvent(MotionEvent.ACTION_DOWN, 1, 0,
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.BUTTON_PRIMARY, 100f, 200f);
        MotionEvent up = pointerEvent(MotionEvent.ACTION_UP, 1, 0,
                InputDevice.SOURCE_TOUCHSCREEN, 0, 100f, 200f);

        assertTrue(handler.handleMotionEvent(down));
        assertTrue(sink.leftDown);

        RuntimeEnvironment.getMasterScheduler().advanceBy(700, TimeUnit.MILLISECONDS);

        assertFalse(sink.leftDown);
        assertTrue(sink.rightDown);

        assertTrue(handler.handleMotionEvent(up));
        assertFalse(sink.rightDown);
    }

    @Test
    public void movingBeyondLongPressDistanceKeepsLeftClick() {
        MotionEvent down = pointerEvent(MotionEvent.ACTION_DOWN, 1, 0,
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.BUTTON_PRIMARY, 100f, 200f);
        MotionEvent drag = pointerEvent(MotionEvent.ACTION_MOVE, 1, 0,
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.BUTTON_PRIMARY, 140f, 200f);

        assertTrue(handler.handleMotionEvent(down));
        assertTrue(handler.handleMotionEvent(drag));

        RuntimeEnvironment.getMasterScheduler().advanceBy(700, TimeUnit.MILLISECONDS);

        assertTrue(sink.leftDown);
        assertFalse(sink.rightDown);
    }

    @Test
    public void movementAfterLongPressIsIgnored() {
        MotionEvent down = pointerEvent(MotionEvent.ACTION_DOWN, 1, 0,
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.BUTTON_PRIMARY, 100f, 200f);
        MotionEvent move = pointerEvent(MotionEvent.ACTION_MOVE, 1, 0,
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.BUTTON_PRIMARY, 300f, 400f);

        assertTrue(handler.handleMotionEvent(down));
        RuntimeEnvironment.getMasterScheduler().advanceBy(700, TimeUnit.MILLISECONDS);
        assertTrue(sink.rightDown);

        int heldX = sink.lastX;
        int heldY = sink.lastY;
        assertTrue(handler.handleMotionEvent(move));

        assertEquals(heldX, sink.lastX);
        assertEquals(heldY, sink.lastY);
    }

    @Test
    public void releaseAllLiftsLongPressRightButton() {
        handler.handleMotionEvent(pointerEvent(MotionEvent.ACTION_DOWN, 1, 0,
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.BUTTON_PRIMARY, 10f, 20f));
        RuntimeEnvironment.getMasterScheduler().advanceBy(700, TimeUnit.MILLISECONDS);
        assertTrue(sink.rightDown);

        handler.releaseAll();

        assertFalse(sink.rightDown);
    }

    private static MotionEvent pointerEvent(int action, int pointerCount, int actionIndex,
                                           int source, int buttonState, float x, float y) {
        MotionEvent.PointerProperties[] properties = new MotionEvent.PointerProperties[pointerCount];
        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[pointerCount];

        for (int i = 0; i < pointerCount; i++) {
            properties[i] = new MotionEvent.PointerProperties();
            properties[i].id = i;
            properties[i].toolType = MotionEvent.TOOL_TYPE_FINGER;

            coords[i] = new MotionEvent.PointerCoords();
            coords[i].x = x + i;
            coords[i].y = y + i;
        }

        int actionWithIndex = action;
        if (action == MotionEvent.ACTION_POINTER_DOWN || action == MotionEvent.ACTION_POINTER_UP) {
            actionWithIndex = action | (actionIndex << MotionEvent.ACTION_POINTER_INDEX_SHIFT);
        }

        return MotionEvent.obtain(0, 0, actionWithIndex, pointerCount, properties, coords,
                0, buttonState, 1f, 1f, DEVICE_ID, 0, source, 0x01000000);
    }

    private static MotionEvent scrollEvent(float vertical, float horizontal, int deviceId) {
        MotionEvent.PointerProperties properties = new MotionEvent.PointerProperties();
        properties.id = 0;
        properties.toolType = MotionEvent.TOOL_TYPE_UNKNOWN;

        MotionEvent.PointerCoords coords = new MotionEvent.PointerCoords();
        coords.setAxisValue(MotionEvent.AXIS_VSCROLL, vertical);
        coords.setAxisValue(MotionEvent.AXIS_HSCROLL, horizontal);

        return MotionEvent.obtain(0, 0, MotionEvent.ACTION_SCROLL, 1,
                new MotionEvent.PointerProperties[]{properties},
                new MotionEvent.PointerCoords[]{coords},
                0, 0, 1f, 1f, deviceId, 0, 0x2, 0x01000000);
    }

    private static class RecordingSink implements QuestTouchInputHandler.MouseSink {
        int lastX;
        int lastY;
        int lastWidth;
        int lastHeight;
        int lastVScroll;
        int lastHScroll;
        boolean leftDown;
        boolean middleDown;
        boolean rightDown;

        @Override
        public void sendMousePosition(short x, short y, short referenceWidth, short referenceHeight) {
            lastX = x;
            lastY = y;
            lastWidth = referenceWidth;
            lastHeight = referenceHeight;
        }

        @Override
        public void sendMouseButtonDown(byte button) {
            if (button == MouseButtonPacket.BUTTON_LEFT) {
                leftDown = true;
            }
            else if (button == MouseButtonPacket.BUTTON_MIDDLE) {
                middleDown = true;
            }
            else if (button == MouseButtonPacket.BUTTON_RIGHT) {
                rightDown = true;
            }
        }

        @Override
        public void sendMouseButtonUp(byte button) {
            if (button == MouseButtonPacket.BUTTON_LEFT) {
                leftDown = false;
            }
            else if (button == MouseButtonPacket.BUTTON_MIDDLE) {
                middleDown = false;
            }
            else if (button == MouseButtonPacket.BUTTON_RIGHT) {
                rightDown = false;
            }
        }

        @Override
        public void sendMouseHighResScroll(short amount) {
            lastVScroll = amount;
        }

        @Override
        public void sendMouseHighResHScroll(short amount) {
            lastHScroll = amount;
        }
    }
}
