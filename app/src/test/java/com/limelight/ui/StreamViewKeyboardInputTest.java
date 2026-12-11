package com.limelight.ui;

import static org.junit.Assert.assertEquals;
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
import java.util.Arrays;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE)
public class StreamViewKeyboardInputTest {
    private StreamView view;
    private RecordingCallbacks callbacks;
    private InputConnection connection;

    @Before
    public void setUp() {
        view = new StreamView(RuntimeEnvironment.getApplication());
        callbacks = new RecordingCallbacks();
        view.setInputCallbacks(callbacks);
        connection = view.onCreateInputConnection(new EditorInfo());
    }

    @Test
    public void isTextEditor() {
        assertTrue(view.onCheckIsTextEditor());
    }

    @Test
    public void commitTextSendsTextImmediately() {
        assertTrue(connection.commitText("a", 1));

        assertTexts("a");
        assertEquals(Arrays.asList(false), callbacks.fromComposition);
        assertTrue(callbacks.keys.isEmpty());
    }

    @Test
    public void composingTextIsKeptLocal() {
        connection.setComposingText("h", 1);
        connection.setComposingText("he", 1);
        connection.setComposingText("hel", 1);

        assertTrue(callbacks.texts.isEmpty());
        assertTrue(callbacks.keys.isEmpty());
    }

    @Test
    public void commitAfterComposingSendsOnlyCommittedText() {
        connection.setComposingText("hel", 1);
        connection.commitText("hello", 5);

        assertTexts("hello");
        assertEquals(Arrays.asList(true), callbacks.fromComposition);
        assertTrue(callbacks.keys.isEmpty());
    }

    @Test
    public void shrinkingCompositionSendsNothing() {
        connection.setComposingText("abc", 1);
        connection.setComposingText("ab", 1);

        assertTrue(callbacks.texts.isEmpty());
        assertTrue(callbacks.keys.isEmpty());
    }

    @Test
    public void replacingCompositionSendsNothing() {
        connection.setComposingText("ab", 1);
        connection.setComposingText("ac", 1);

        assertTrue(callbacks.texts.isEmpty());
        assertTrue(callbacks.keys.isEmpty());
    }

    @Test
    public void finishComposingSendsBufferedTextOnce() {
        connection.setComposingText("hi", 1);
        connection.finishComposingText();
        connection.finishComposingText();

        assertTexts("hi");
        assertEquals(Arrays.asList(true), callbacks.fromComposition);
        assertTrue(callbacks.keys.isEmpty());
    }

    @Test
    public void deletingInsideCompositionDoesNotReachHost() {
        connection.setComposingText("abc", 1);
        connection.deleteSurroundingText(1, 0);

        assertTrue(callbacks.texts.isEmpty());
        assertTrue(callbacks.keys.isEmpty());

        connection.finishComposingText();
        assertTexts("ab");
    }

    @Test
    public void deletingPastCompositionSendsOnlyTheExcess() {
        connection.setComposingText("abc", 1);
        connection.deleteSurroundingText(5, 0);

        assertEquals(4, callbacks.keys.size());
        assertEquals(KeyEvent.KEYCODE_DEL, callbacks.keys.get(0).intValue());
        assertEquals(KeyEvent.KEYCODE_DEL, callbacks.keys.get(2).intValue());
        assertEquals(Arrays.asList(true, false, true, false), callbacks.keyDowns);
        assertTrue(callbacks.texts.isEmpty());
    }

    @Test
    public void forwardDeleteAlwaysReachesHost() {
        connection.deleteSurroundingText(0, 2);

        assertEquals(4, callbacks.keys.size());
        assertEquals(KeyEvent.KEYCODE_FORWARD_DEL, callbacks.keys.get(0).intValue());
        assertEquals(Arrays.asList(true, false, true, false), callbacks.keyDowns);
    }

    @Test
    public void emptyCommitCancelsComposition() {
        connection.setComposingText("abc", 1);
        connection.commitText("", 0);
        connection.finishComposingText();

        assertTrue(callbacks.texts.isEmpty());
        assertTrue(callbacks.keys.isEmpty());
    }

    @Test
    public void newConnectionCommitsPendingComposition() {
        connection.setComposingText("hi", 1);
        view.onCreateInputConnection(new EditorInfo());

        assertTexts("hi");
        assertEquals(Arrays.asList(true), callbacks.fromComposition);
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
        StreamView unboundView = new StreamView(RuntimeEnvironment.getApplication());
        InputConnection unbound = unboundView.onCreateInputConnection(new EditorInfo());

        assertTrue(unbound.commitText("x", 1));
        assertTrue(unbound.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL)));
        assertTrue(unbound.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL)));
    }

    private void assertTexts(String... expected) {
        assertEquals(Arrays.asList(expected), callbacks.texts);
    }

    private static class RecordingCallbacks implements StreamView.InputCallbacks {
        final List<String> texts = new ArrayList<>();
        final List<Boolean> fromComposition = new ArrayList<>();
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
        public boolean handleTextInput(String value, boolean fromComposition) {
            texts.add(value);
            this.fromComposition.add(fromComposition);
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
