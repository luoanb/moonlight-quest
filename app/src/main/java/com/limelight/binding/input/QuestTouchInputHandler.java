package com.limelight.binding.input;

import android.util.SparseBooleanArray;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.os.Handler;
import android.os.Looper;

import com.limelight.nvstream.input.MouseButtonPacket;

/**
 * Maps the pointer, click, scroll and grip events that Quest injects into 2D apps
 * onto host mouse actions. These events have no Android InputDevice attached.
 */
public class QuestTouchInputHandler {
    private static final int WHEEL_DELTA = 120;
    private static final int LONG_PRESS_TIME_MS = 650;
    private static final int LONG_PRESS_DISTANCE_PX = 30;

    public interface MouseSink {
        void sendMousePosition(short x, short y, short referenceWidth, short referenceHeight);
        void sendMouseButtonDown(byte button);
        void sendMouseButtonUp(byte button);
        void sendMouseHighResScroll(short amount);
        void sendMouseHighResHScroll(short amount);
    }

    private final MouseSink mouseSink;
    private final View streamView;
    private final int touchSlop;

    private final SparseBooleanArray leftDownDevices = new SparseBooleanArray();
    private final SparseBooleanArray middleDownDevices = new SparseBooleanArray();
    private boolean leftButtonDown;
    private boolean middleButtonDown;
    private boolean rightButtonDown;
    private boolean longPressPending;
    private float longPressAnchorRawX;
    private float longPressAnchorRawY;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private float dragAnchorRawX;
    private float dragAnchorRawY;
    private boolean dragThresholdExceeded;

    private final Runnable longPressRunnable = new Runnable() {
        @Override
        public void run() {
            if (!longPressPending) {
                return;
            }
            longPressPending = false;

            // A press held in place is a right click: release the left button
            // and press the right one at the same position.
            releaseLeftButton();
            if (!rightButtonDown) {
                rightButtonDown = true;
                InputLogger.logSendMouse(InputLogger.SEND_BUTTON, MouseButtonPacket.BUTTON_RIGHT, 1, 0);
                mouseSink.sendMouseButtonDown(MouseButtonPacket.BUTTON_RIGHT);
            }
        }
    };

    public QuestTouchInputHandler(MouseSink mouseSink, View streamView) {
        this.mouseSink = mouseSink;
        this.streamView = streamView;
        this.touchSlop = ViewConfiguration.get(streamView.getContext()).getScaledTouchSlop();
    }

    /**
     * Handles one motion event. Returns true when the event belongs to the Quest
     * injected pointer stream and has been consumed.
     */
    public boolean handleMotionEvent(MotionEvent event) {
        if (event == null) {
            return false;
        }

        if (event.getActionMasked() == MotionEvent.ACTION_SCROLL) {
            return handleScroll(event);
        }

        if (!isQuestPointerEvent(event)) {
            return false;
        }

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_HOVER_ENTER:
            case MotionEvent.ACTION_HOVER_MOVE:
                updateCursorDuringPress(event);
                return true;

            case MotionEvent.ACTION_HOVER_EXIT:
                return true;

            case MotionEvent.ACTION_DOWN:
                updateCursor(event);
                beginDragTracking(event);
                startLongPress(event);
                setLeftDown(event.getDeviceId(), true);
                return true;

            case MotionEvent.ACTION_MOVE:
                if (rightButtonDown) {
                    // The gesture became a right click; ignore movement so it
                    // stays a click instead of a right-button drag.
                    return true;
                }
                if (longPressPending && exceedsLongPressDistance(event)) {
                    cancelLongPress();
                }
                updateCursorDuringPress(event);
                return true;

            case MotionEvent.ACTION_UP:
                cancelLongPress();
                if (rightButtonDown) {
                    releaseRightButton();
                    resetDragTrackingIfReleased();
                    return true;
                }
                if (!leftButtonDown || dragThresholdExceeded) {
                    updateCursor(event);
                }
                releaseDevice(event.getDeviceId());
                resetDragTrackingIfReleased();
                return true;

            case MotionEvent.ACTION_CANCEL:
                cancelLongPress();
                releaseRightButton();
                releaseDevice(event.getDeviceId());
                resetDragTrackingIfReleased();
                return true;

            case MotionEvent.ACTION_POINTER_DOWN:
                if (event.getActionIndex() > 0) {
                    setMiddleDown(event.getDeviceId(), true);
                }
                return true;

            case MotionEvent.ACTION_POINTER_UP:
                if (event.getActionIndex() == 0) {
                    releaseLeft(event.getDeviceId());
                    resetDragTrackingIfReleased();
                }
                else {
                    setMiddleDown(event.getDeviceId(), false);
                }
                return true;

            default:
                return false;
        }
    }

    /**
     * Releases every button this handler pressed. Must be called when input
     * grabbing stops so no button remains held on the host.
     */
    public void releaseAll() {
        cancelLongPress();
        releaseRightButton();

        if (leftButtonDown) {
            leftButtonDown = false;
            InputLogger.logSendMouse(InputLogger.SEND_BUTTON, MouseButtonPacket.BUTTON_LEFT, 0, 0);
            mouseSink.sendMouseButtonUp(MouseButtonPacket.BUTTON_LEFT);
        }

        if (middleButtonDown) {
            middleButtonDown = false;
            InputLogger.logSendMouse(InputLogger.SEND_BUTTON, MouseButtonPacket.BUTTON_MIDDLE, 0, 0);
            mouseSink.sendMouseButtonUp(MouseButtonPacket.BUTTON_MIDDLE);
        }

        leftDownDevices.clear();
        middleDownDevices.clear();
        dragThresholdExceeded = false;
    }

    private void startLongPress(MotionEvent event) {
        cancelLongPress();
        longPressPending = true;
        longPressAnchorRawX = event.getRawX();
        longPressAnchorRawY = event.getRawY();
        handler.postDelayed(longPressRunnable, LONG_PRESS_TIME_MS);
    }

    private void cancelLongPress() {
        longPressPending = false;
        handler.removeCallbacks(longPressRunnable);
    }

    private boolean exceedsLongPressDistance(MotionEvent event) {
        float dx = event.getRawX() - longPressAnchorRawX;
        float dy = event.getRawY() - longPressAnchorRawY;
        return dx * dx + dy * dy > (float) LONG_PRESS_DISTANCE_PX * LONG_PRESS_DISTANCE_PX;
    }

    private void releaseLeftButton() {
        leftDownDevices.clear();
        if (!leftButtonDown) {
            return;
        }
        leftButtonDown = false;
        InputLogger.logSendMouse(InputLogger.SEND_BUTTON, MouseButtonPacket.BUTTON_LEFT, 0, 0);
        mouseSink.sendMouseButtonUp(MouseButtonPacket.BUTTON_LEFT);
    }

    private void releaseRightButton() {
        if (!rightButtonDown) {
            return;
        }
        rightButtonDown = false;
        InputLogger.logSendMouse(InputLogger.SEND_BUTTON, MouseButtonPacket.BUTTON_RIGHT, 0, 0);
        mouseSink.sendMouseButtonUp(MouseButtonPacket.BUTTON_RIGHT);
    }

    private void beginDragTracking(MotionEvent event) {
        // The press that turns the left button on defines the click anchor. A
        // second device pressing while the button is already down must not
        // re-anchor an in-progress drag.
        if (!leftButtonDown) {
            dragAnchorRawX = event.getRawX();
            dragAnchorRawY = event.getRawY();
            dragThresholdExceeded = false;
        }
    }

    private void updateCursorDuringPress(MotionEvent event) {
        // Suppress hand tremor while the left button is held so a tap does not
        // become a drag on the host. Once the slop is exceeded, keep forwarding
        // movement (including movement back inside the slop) until release.
        if (!leftButtonDown || dragThresholdExceeded) {
            updateCursor(event);
            return;
        }

        float dx = event.getRawX() - dragAnchorRawX;
        float dy = event.getRawY() - dragAnchorRawY;
        if (dx * dx + dy * dy > (float) touchSlop * touchSlop) {
            dragThresholdExceeded = true;
            updateCursor(event);
        }
    }

    private void resetDragTrackingIfReleased() {
        if (!leftButtonDown) {
            dragThresholdExceeded = false;
        }
    }

    private boolean handleScroll(MotionEvent event) {
        // vrshell injects scroll with the shared virtual device id -1. A real
        // mouse or touchpad scroll carries its own positive device id.
        if (event.getDeviceId() != -1) {
            return false;
        }

        short vertical = (short) Math.round(event.getAxisValue(MotionEvent.AXIS_VSCROLL) * WHEEL_DELTA);
        short horizontal = (short) Math.round(event.getAxisValue(MotionEvent.AXIS_HSCROLL) * WHEEL_DELTA);

        if (vertical == 0 && horizontal == 0) {
            return true;
        }

        if (vertical != 0) {
            InputLogger.logSendMouse(InputLogger.SEND_SCROLL, vertical, 0, 0);
            mouseSink.sendMouseHighResScroll(vertical);
        }

        if (horizontal != 0) {
            InputLogger.logSendMouse(InputLogger.SEND_SCROLL, 0, horizontal, 0);
            mouseSink.sendMouseHighResHScroll(horizontal);
        }

        return true;
    }

    private static boolean isQuestPointerEvent(MotionEvent event) {
        return event.getDevice() == null
                && event.getDeviceId() > 0
                && event.getSource() == InputDevice.SOURCE_TOUCHSCREEN
                && event.getPointerCount() > 0
                && event.getToolType(0) == MotionEvent.TOOL_TYPE_FINGER;
    }

    private void updateCursor(MotionEvent event) {
        int width = streamView.getWidth();
        int height = streamView.getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }

        // Hover and touch events can arrive through different dispatch paths and
        // therefore use different coordinate spaces. Raw coordinates are always
        // screen-based, so normalize them against the stream view's screen origin.
        int[] location = new int[2];
        streamView.getLocationOnScreen(location);
        int x = Math.round(event.getRawX() - location[0]);
        int y = Math.round(event.getRawY() - location[1]);
        x = Math.max(0, Math.min(x, width));
        y = Math.max(0, Math.min(y, height));

        InputLogger.logSendMouse(InputLogger.SEND_POSITION, x, y, width);
        mouseSink.sendMousePosition((short) x, (short) y, (short) width, (short) height);
    }

    private void setLeftDown(int deviceId, boolean down) {
        if (down) {
            if (!leftDownDevices.get(deviceId)) {
                leftDownDevices.put(deviceId, true);
            }
            if (!leftButtonDown) {
                leftButtonDown = true;
                InputLogger.logSendMouse(InputLogger.SEND_BUTTON, MouseButtonPacket.BUTTON_LEFT, 1, 0);
                mouseSink.sendMouseButtonDown(MouseButtonPacket.BUTTON_LEFT);
            }
        }
        else {
            releaseLeft(deviceId);
        }
    }

    private void setMiddleDown(int deviceId, boolean down) {
        if (down) {
            if (!middleDownDevices.get(deviceId)) {
                middleDownDevices.put(deviceId, true);
            }
            if (!middleButtonDown) {
                middleButtonDown = true;
                InputLogger.logSendMouse(InputLogger.SEND_BUTTON, MouseButtonPacket.BUTTON_MIDDLE, 1, 0);
                mouseSink.sendMouseButtonDown(MouseButtonPacket.BUTTON_MIDDLE);
            }
        }
        else {
            releaseMiddle(deviceId);
        }
    }

    private void releaseDevice(int deviceId) {
        releaseLeft(deviceId);
        releaseMiddle(deviceId);
    }

    private void releaseLeft(int deviceId) {
        if (!leftDownDevices.get(deviceId)) {
            return;
        }

        leftDownDevices.delete(deviceId);
        if (leftDownDevices.size() == 0 && leftButtonDown) {
            leftButtonDown = false;
            InputLogger.logSendMouse(InputLogger.SEND_BUTTON, MouseButtonPacket.BUTTON_LEFT, 0, 0);
            mouseSink.sendMouseButtonUp(MouseButtonPacket.BUTTON_LEFT);
        }
    }

    private void releaseMiddle(int deviceId) {
        if (!middleDownDevices.get(deviceId)) {
            return;
        }

        middleDownDevices.delete(deviceId);
        if (middleDownDevices.size() == 0 && middleButtonDown) {
            middleButtonDown = false;
            InputLogger.logSendMouse(InputLogger.SEND_BUTTON, MouseButtonPacket.BUTTON_MIDDLE, 0, 0);
            mouseSink.sendMouseButtonUp(MouseButtonPacket.BUTTON_MIDDLE);
        }
    }
}
