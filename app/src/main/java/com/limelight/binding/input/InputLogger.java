package com.limelight.binding.input;

import android.util.Log;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.KeyEvent;
import android.view.MotionEvent;

import com.limelight.BuildConfig;

import java.util.Locale;

/**
 * Debug-only gamepad input logger used to diagnose Quest controller behavior.
 */
public final class InputLogger {
    public static final String TAG = "MQInput";

    public static final int DEVICE_ADDED = 0;
    public static final int DEVICE_REMOVED = 1;
    public static final int DEVICE_CHANGED = 2;

    public static final int ENTRY_KEY = 0;
    public static final int ENTRY_MOTION = 1;

    public static final int SEND_MOVE = 0;
    public static final int SEND_BUTTON = 1;
    public static final int SEND_SCROLL = 2;
    public static final int SEND_POSITION = 3;

    private static final String MISSING = "-";
    private static final int MAX_AXIS = 63;

    private InputLogger() {
    }

    public static boolean isEnabled() {
        return BuildConfig.DEBUG;
    }

    public static void logDevice(int deviceEvent, InputDevice device) {
        if (!isEnabled() || device == null) {
            return;
        }

        try {
            StringBuilder line = new StringBuilder("dev event=");
            line.append(deviceEventName(deviceEvent))
                    .append(" id=").append(device.getId())
                    .append(" name=").append(sanitize(device.getName()))
                    .append(" descriptor=").append(sanitize(device.getDescriptor()))
                    .append(" vendor=").append(device.getVendorId())
                    .append(" product=").append(device.getProductId())
                    .append(" sources=0x").append(Integer.toHexString(device.getSources()))
                    .append(" keyboardType=").append(device.getKeyboardType())
                    .append(" axes=[");

            boolean first = true;
            for (InputDevice.MotionRange range : device.getMotionRanges()) {
                if (!first) {
                    line.append(',');
                }
                first = false;
                line.append(MotionEvent.axisToString(range.getAxis()))
                        .append(':').append(formatFloat(range.getMin()))
                        .append("..").append(formatFloat(range.getMax()));
            }
            line.append(']');
            Log.i(TAG, line.toString());
        } catch (Throwable ignored) {
            // Logging must never affect input handling.
        }
    }

    /**
     * Logs an event at the Activity dispatch entry, before any view can consume it.
     */
    public static void logDispatch(int kind, InputEvent event) {
        if (kind == ENTRY_KEY && event instanceof KeyEvent) {
            logKeyInternal((KeyEvent) event, MISSING, "dispatch ");
        } else if (kind == ENTRY_MOTION && event instanceof MotionEvent) {
            logMotionInternal((MotionEvent) event, MISSING, "dispatch ");
        }
    }

    public static void logEntry(int kind, InputEvent event, boolean handled) {
        String handledText = handled ? "true" : "false";

        if (kind == ENTRY_KEY && event instanceof KeyEvent) {
            logKeyInternal((KeyEvent) event, handledText, "entry ");
        } else if (kind == ENTRY_MOTION && event instanceof MotionEvent) {
            logMotionInternal((MotionEvent) event, handledText, "entry ");
        }
    }

    public static void logKeyEvent(KeyEvent event, boolean handled) {
        logKeyInternal(event, handled ? "true" : "false", "");
    }

    private static void logKeyInternal(KeyEvent event, String handled, String prefix) {
        if (!isEnabled() || event == null) {
            return;
        }

        try {
            InputDevice device = event.getDevice();
            Log.i(TAG, prefix + "key"
                    + " dev=" + event.getDeviceId()
                    + " name=" + deviceName(device)
                    + " src=0x" + Integer.toHexString(event.getSource())
                    + " code=" + event.getKeyCode()
                    + '(' + KeyEvent.keyCodeToString(event.getKeyCode()) + ')'
                    + " action=" + keyActionName(event.getAction())
                    + " scan=" + event.getScanCode()
                    + " meta=0x" + Integer.toHexString(event.getMetaState())
                    + " repeat=" + event.getRepeatCount()
                    + " flags=0x" + Integer.toHexString(event.getFlags())
                    + " eventTime=" + event.getEventTime()
                    + " downTime=" + event.getDownTime()
                    + " handled=" + handled);
        } catch (Throwable ignored) {
            // Logging must never affect input handling.
        }
    }

    public static void logMotionEvent(MotionEvent event, boolean handled) {
        logMotionInternal(event, handled ? "true" : "false", "");
    }

    private static void logMotionInternal(MotionEvent event, String handled, String prefix) {
        if (!isEnabled() || event == null) {
            return;
        }

        try {
            InputDevice device = event.getDevice();
            int actionIndex = event.getActionIndex();
            String toolType = event.getPointerCount() > 0
                    ? Integer.toString(event.getToolType(Math.min(actionIndex, event.getPointerCount() - 1)))
                    : MISSING;

            Log.i(TAG, prefix + "motion"
                    + " dev=" + event.getDeviceId()
                    + " name=" + deviceName(device)
                    + " src=0x" + Integer.toHexString(event.getSource())
                    + " action=" + motionActionName(event.getActionMasked())
                    + " actionIndex=" + actionIndex
                    + " pointerCount=" + event.getPointerCount()
                    + " buttonState=0x" + Integer.toHexString(event.getButtonState())
                    + " flags=0x" + Integer.toHexString(event.getFlags())
                    + " edgeFlags=0x" + Integer.toHexString(event.getEdgeFlags())
                    + " toolType=" + toolType
                    + " x=" + formatFloat(event.getX())
                    + " y=" + formatFloat(event.getY())
                    + " rawX=" + formatFloat(event.getRawX())
                    + " rawY=" + formatFloat(event.getRawY())
                    + " pressure=" + formatFloat(event.getPressure())
                    + " axes=[" + buildAxisValues(event) + ']'
                    + " eventTime=" + event.getEventTime()
                    + " downTime=" + event.getDownTime()
                    + " handled=" + handled);
        } catch (Throwable ignored) {
            // Logging must never affect input handling.
        }
    }

    private static String buildAxisValues(MotionEvent event) {
        StringBuilder axes = new StringBuilder();
        appendAxis(axes, MotionEvent.AXIS_VSCROLL, event.getAxisValue(MotionEvent.AXIS_VSCROLL));
        appendAxis(axes, MotionEvent.AXIS_HSCROLL, event.getAxisValue(MotionEvent.AXIS_HSCROLL));

        for (int axis = 0; axis <= MAX_AXIS; axis++) {
            if (axis == MotionEvent.AXIS_VSCROLL || axis == MotionEvent.AXIS_HSCROLL) {
                continue;
            }
            float value = event.getAxisValue(axis);
            if (value != 0f) {
                appendAxis(axes, axis, value);
            }
        }
        return axes.toString();
    }

    private static void appendAxis(StringBuilder axes, int axis, float value) {
        if (axes.length() > 0) {
            axes.append(',');
        }
        axes.append(MotionEvent.axisToString(axis))
                .append('=').append(formatFloat(value));
    }

    private static String deviceName(InputDevice device) {
        return device != null ? sanitize(device.getName()) : MISSING;
    }

    public static void logMouseEmulation(boolean active, int controllerIndex) {
        if (!isEnabled()) {
            return;
        }

        try {
            Log.i(TAG, "state mouseEmulation=" + (active ? "ON" : "OFF")
                    + " controllerIndex=" + controllerIndex);
        } catch (Throwable ignored) {
            // Logging must never affect input handling.
        }
    }

    public static void logSendMouse(int action, int value1, int value2, int value3) {
        if (!isEnabled()) {
            return;
        }

        try {
            Log.i(TAG, "send mouse action=" + sendActionName(action)
                    + " v1=" + value1
                    + " v2=" + value2
                    + " v3=" + value3);
        } catch (Throwable ignored) {
            // Logging must never affect input handling.
        }
    }

    private static String sendActionName(int action) {
        switch (action) {
            case SEND_MOVE:
                return "move";
            case SEND_BUTTON:
                return "button";
            case SEND_SCROLL:
                return "scroll";
            case SEND_POSITION:
                return "position";
            default:
                return "unknown(" + action + ')';
        }
    }

    private static String deviceEventName(int deviceEvent) {
        switch (deviceEvent) {
            case DEVICE_ADDED:
                return "added";
            case DEVICE_REMOVED:
                return "removed";
            case DEVICE_CHANGED:
                return "changed";
            default:
                return "unknown(" + deviceEvent + ')';
        }
    }

    private static String keyActionName(int action) {
        switch (action) {
            case KeyEvent.ACTION_DOWN:
                return "down";
            case KeyEvent.ACTION_UP:
                return "up";
            case KeyEvent.ACTION_MULTIPLE:
                return "multiple";
            default:
                return Integer.toString(action);
        }
    }

    private static String motionActionName(int action) {
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                return "down";
            case MotionEvent.ACTION_UP:
                return "up";
            case MotionEvent.ACTION_MOVE:
                return "move";
            case MotionEvent.ACTION_CANCEL:
                return "cancel";
            case MotionEvent.ACTION_OUTSIDE:
                return "outside";
            case MotionEvent.ACTION_POINTER_DOWN:
                return "pointer_down";
            case MotionEvent.ACTION_POINTER_UP:
                return "pointer_up";
            case MotionEvent.ACTION_HOVER_MOVE:
                return "hover_move";
            case MotionEvent.ACTION_HOVER_ENTER:
                return "hover_enter";
            case MotionEvent.ACTION_HOVER_EXIT:
                return "hover_exit";
            case MotionEvent.ACTION_SCROLL:
                return "scroll";
            default:
                return Integer.toString(action);
        }
    }

    private static String sanitize(String value) {
        if (value == null) {
            return "?";
        }
        return value.replace('\n', ' ').replace('\r', ' ');
    }

    private static String formatFloat(float value) {
        return String.format(Locale.US, "%.3f", value);
    }
}
