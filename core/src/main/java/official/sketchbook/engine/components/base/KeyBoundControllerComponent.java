package official.sketchbook.engine.components.base;

import com.badlogic.gdx.Gdx;
import official.sketchbook.engine.components.interfaces.util.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

public abstract class KeyBoundControllerComponent implements Component {

    protected final Map<Integer, Consumer<Boolean>> keyBindings;
    protected final Map<Integer, Boolean> keyStates;

    protected boolean disposed = false;

    public KeyBoundControllerComponent() {
        this.keyBindings = new HashMap<>();
        this.keyStates = new HashMap<>();
    }

    public void bindKey(int key, Consumer<Boolean> action) {
        keyBindings.put(key, action);
        keyStates.put(key, false); // Inicializa como solto
    }

    public void handleKeyDown(int keycode) {
        if (keyBindings.containsKey(keycode) && !keyStates.get(keycode)) {
            keyStates.put(keycode, true);
            keyBindings.get(keycode).accept(true);
        }
    }

    public void handleKeyUp(int keycode) {
        if (keyBindings.containsKey(keycode) && keyStates.get(keycode)) {
            keyStates.put(keycode, false);
            keyBindings.get(keycode).accept(false);
        }
    }

    @Override
    public void update(float delta) {
        checkKeyStates();
    }

    @Override
    public void postUpdate() {

    }

    protected boolean isBindingPressed(int key) { return Gdx.input.isKeyPressed(key); }

    private void checkKeyStates() {
        for (int key : keyBindings.keySet()) {
            boolean isPressed = isBindingPressed(key);
            boolean wasPressed = keyStates.get(key);

            if (isPressed && !wasPressed) {
                handleKeyDown(key);
            } else if (!isPressed && wasPressed) {
                handleKeyUp(key);
            }
        }
    }

    @Override
    public void executeDispose() {
        cleanList();
    }

    public boolean isDisposed() {
        return disposed;
    }

    public void setDisposed(boolean disposed) {
        this.disposed = disposed;
    }

    private void cleanList() {
        this.keyBindings.clear();
        this.keyStates.clear();
    }
}
