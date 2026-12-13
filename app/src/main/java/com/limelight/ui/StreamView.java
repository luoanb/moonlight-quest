package com.limelight.ui;

import android.annotation.TargetApi;
import android.content.Context;
import android.text.InputType;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.SurfaceView;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

public class StreamView extends SurfaceView {
    private double desiredAspectRatio;
    private InputCallbacks inputCallbacks;
    private String composingText = "";

    public void setDesiredAspectRatio(double aspectRatio) {
        this.desiredAspectRatio = aspectRatio;
    }

    public void setInputCallbacks(InputCallbacks callbacks) {
        this.inputCallbacks = callbacks;
    }

    public StreamView(Context context) {
        super(context);
    }

    public StreamView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public StreamView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public StreamView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        // If no fixed aspect ratio has been provided, simply use the default onMeasure() behavior
        if (desiredAspectRatio == 0) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            return;
        }

        // Based on code from: https://www.buzzingandroid.com/2012/11/easy-measuring-of-custom-views-with-specific-aspect-ratio/
        int widthSize = MeasureSpec.getSize(widthMeasureSpec);
        int heightSize = MeasureSpec.getSize(heightMeasureSpec);

        int measuredHeight, measuredWidth;
        if (widthSize > heightSize * desiredAspectRatio) {
            measuredHeight = heightSize;
            measuredWidth = (int)(measuredHeight * desiredAspectRatio);
        } else {
            measuredWidth = widthSize;
            measuredHeight = (int)(measuredWidth / desiredAspectRatio);
        }

        setMeasuredDimension(measuredWidth, measuredHeight);
    }

    @Override
    public boolean onKeyPreIme(int keyCode, KeyEvent event) {
        // This callbacks allows us to override dumb IME behavior like when
        // Samsung's default keyboard consumes Shift+Space.
        if (inputCallbacks != null) {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                if (inputCallbacks.handleKeyDown(event)) {
                    return true;
                }
            }
            else if (event.getAction() == KeyEvent.ACTION_UP) {
                if (inputCallbacks.handleKeyUp(event)) {
                    return true;
                }
            }
        }

        return super.onKeyPreIme(keyCode, event);
    }

    @Override
    public boolean onCheckIsTextEditor() {
        // Act as the IME target for the stream surface. Without an input
        // connection, soft keyboards keep characters in their own composing
        // state and only commit them when the keyboard is dismissed.
        return true;
    }

    @Override
    public InputConnection onCreateInputConnection(EditorInfo outAttrs) {
        outAttrs.inputType = InputType.TYPE_CLASS_TEXT |
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS |
                InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD;
        outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI |
                EditorInfo.IME_FLAG_NO_FULLSCREEN |
                EditorInfo.IME_ACTION_NONE;
        outAttrs.initialCapsMode = 0;

        // A previous connection may have been closed while the IME still had
        // an uncommitted composition. Treat it as committed rather than
        // silently dropping text; the new connection starts empty.
        commitPendingComposition();

        return new BaseInputConnection(this, false) {
            @Override
            public boolean commitText(CharSequence text, int newCursorPosition) {
                String committed = text != null ? text.toString() : "";
                boolean fromComposition = !composingText.isEmpty();
                composingText = "";

                if (!committed.isEmpty()) {
                    sendTextInput(committed, fromComposition);
                }
                return true;
            }

            @Override
            public boolean setComposingText(CharSequence text, int newCursorPosition) {
                // Keep the composition local. Forwarding it would make the
                // host input method compose the same input a second time.
                composingText = text != null ? text.toString() : "";
                return true;
            }

            @Override
            public boolean finishComposingText() {
                // Ending a composition keeps its text, so send the buffered
                // composition as one commit.
                commitPendingComposition();
                return true;
            }

            @Override
            public boolean deleteSurroundingText(int beforeLength, int afterLength) {
                // Deletions inside the local composition only change the
                // buffer. Only deletions that reach committed text go to the
                // host, otherwise the host would delete unrelated characters.
                int localDeleted = Math.min(beforeLength, composingText.length());
                if (localDeleted > 0) {
                    composingText = composingText.substring(0, composingText.length() - localDeleted);
                }

                for (int i = localDeleted; i < beforeLength; i++) {
                    sendTextKey(KeyEvent.KEYCODE_DEL);
                }
                for (int i = 0; i < afterLength; i++) {
                    sendTextKey(KeyEvent.KEYCODE_FORWARD_DEL);
                }
                return true;
            }

            @Override
            public boolean sendKeyEvent(KeyEvent event) {
                // Keys without a text representation (backspace, enter, arrows)
                // must keep flowing through the normal stream input path.
                if (inputCallbacks != null) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN) {
                        return inputCallbacks.handleTextKey(event.getKeyCode(), true);
                    }
                    else if (event.getAction() == KeyEvent.ACTION_UP) {
                        return inputCallbacks.handleTextKey(event.getKeyCode(), false);
                    }
                }
                return true;
            }
        };
    }

    private void commitPendingComposition() {
        if (composingText.isEmpty()) {
            return;
        }

        String committed = composingText;
        composingText = "";
        sendTextInput(committed, true);
    }

    private void sendTextInput(String text, boolean fromComposition) {
        if (inputCallbacks != null) {
            inputCallbacks.handleTextInput(text, fromComposition);
        }
    }

    private void sendTextKey(int keyCode) {
        if (inputCallbacks == null) {
            return;
        }

        inputCallbacks.handleTextKey(keyCode, true);
        inputCallbacks.handleTextKey(keyCode, false);
    }

    public interface InputCallbacks {
        boolean handleKeyUp(KeyEvent event);
        boolean handleKeyDown(KeyEvent event);
        boolean handleTextInput(String text, boolean fromComposition);
        boolean handleTextKey(int androidKeyCode, boolean down);
    }
}
