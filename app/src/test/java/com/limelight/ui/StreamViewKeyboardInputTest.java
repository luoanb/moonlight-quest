package com.limelight.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE)
public class StreamViewKeyboardInputTest {
    private RecordingCallbacks callbacks;
    private InputConnection connection;

    @Before
    public void setUp() {
        StreamView view = new StreamView(RuntimeEnvironment.getApplication());
        callbacks = new RecordingCallbacks();
        view.setInputCallbacks(callbacks);
        connection = view.onCreateInputConnection(new EditorInfo());
    }

    @Test
    public void isTextEditor() {
        StreamView view = new StreamView(RuntimeEnvironment.getApplication());
        assertTrue(view.onCheckIsTextEditor());
    }

    @Test
    public void commitTextSendsTextImmediately() {
        assertTrue(connection.commitText("a", 1));
        assertEquals("a", callbacks.text.toString());
        assertTrue(callbacks.keys.isEmpty());
    }

    @Test
    public void composingTextForwardsOnlyAddedSuffix() {
        connection.setComposingText("h", 1);
        connection.setComposingText("he", 1);
        connection.setComposingText("hel", 1);

        assertEquals("hel", callbacks.text.toString());
        assertTrue(callbacks.keys.isEmpty());
    }

    @Test
    public void shrinkingCompositionSendsBackspace() {
        connection.setComposingText("abc", 1);
        connection.setComposingText("ab", 1);

        assertEquals("abc", callbacks.text.toString());
        assertBackspacePair();
    }

    @Test
    public void replacingCompositionSendsBackspaceThenNewText() {
        connection.setComposingText("ab", 1);
        connection.setComposingText("ac", 1);

        assertEquals("abc", callbacks.text.toString());
        assertBackspacePair();
    }

    @Test
    public void deleteSurroundingTextKeepsCompositionInSync() {
        connection.setComposingText("abc", 1);
        connection.deleteSurroundingText(1, 0);
        connection.commitText("ab", 2);

        assertEquals("abc", callbacks.text.toString());
        assertEquals(2, callbacks.keys.size());
    }

    private void assertBackspacePair() {
        assertEquals(2, callbacks.keys.size());
        assertEquals(KeyEvent.KEYCODE_DEL, callbacks.keys.get(0).intValue());
        assertEquals(KeyEvent.KEYCODE_DEL, callbacks.keys.get(1).intValue());
        assertTrue(callbacks.keyDowns.get(0));
        assertFalse(callbacks.keyDowns.get(1));
    }

    @Test
    public void commitAfterComposingDoesNotRepeatText() {
        connection.setComposingText("hel", 1);
        connection.commitText("hello", 5);

        assertEquals("hello", callbacks.text.toString());
        assertTrue(callbacks.keys.isEmpty());
    }

    @Test
    public void finishComposingDoesNotResendText() {
        connection.setComposingText("hi", 1);
        connection.finishComposingText();

        assertEquals("hi", callbacks.text.toString());
        assertTrue(callbacks.keys.isEmpty());
    }

    @Test
    public void keyEventUsesTextKeyPath() {
        assertTrue(connection.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL)));

        assertEquals(1, callbacks.keys.size());
        assertEquals(KeyEvent.KEYCODE_DEL, callbacks.keys.get(0).intValue());
        assertTrue(callbacks.keyDowns.get(0));
    }

    @Test
    public void inputWithoutCallbacksIsSafe() {
        StreamView view = new StreamView(RuntimeEnvironment.getApplication());
        InputConnection unbound = view.onCreateInputConnection(new EditorInfo());

        assertTrue(unbound.commitText("x", 1));
        assertTrue(unbound.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL)));
        assertTrue(unbound.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL)));
    }

    private static class RecordingCallbacks implements StreamView.InputCallbacks {
        final StringBuilder text = new StringBuilder();
        final List<Integer> keys = new ArrayList<>();
        final List<Boolean> keyDowns = new ArrayList<>();

        @Override
        public boolean handleKeyUp(KeyEvent event) {
            return false;
        }

        @Override
        public boolean handleKeyDown(KeyEvent event) {
            return false;
        }

        @Override
        public boolean handleTextInput(String value) {
            text.append(value);
            return true;
        }

        @Override
        public boolean handleTextKey(int androidKeyCode, boolean down) {
            keys.add(androidKeyCode);
            keyDowns.add(down);
            return true;
        }
    }
}
