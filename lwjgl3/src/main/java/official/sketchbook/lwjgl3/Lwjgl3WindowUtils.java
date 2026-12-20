package official.sketchbook.lwjgl3;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics;
import official.sketchbook.engine.util.WindowUtils;

import static org.lwjgl.glfw.GLFW.*;

public final class Lwjgl3WindowUtils implements WindowUtils {
    private Lwjgl3Graphics graphics() {
        return (Lwjgl3Graphics) Gdx.graphics;
    }

    private long handle() {
        return graphics().getWindow().getWindowHandle();
    }

    @Override
    public int getWidth() {
        return graphics().getLogicalWidth();
    }

    @Override
    public int getHeight() {
        return graphics().getLogicalHeight();
    }

    @Override
    public boolean isMaximized() {
        return glfwGetWindowAttrib(handle(), GLFW_MAXIMIZED) == GLFW_TRUE;
    }

    @Override
    public boolean isMinimized() {
        return graphics().getWindow().isIconified();
    }

    @Override
    public void maximize() {
        graphics().getWindow().maximizeWindow();
    }

    @Override
    public void restore() {
        graphics().getWindow().restoreWindow();
    }

    @Override
    public void resize(int width, int height) {
        glfwSetWindowSize(handle(), width, height);
    }

    @Override
    public void setFullscreen() {
        if (glfwGetPlatform() != GLFW_PLATFORM_WAYLAND) {
            Gdx.graphics.setFullscreenMode(Gdx.graphics.getDisplayMode());
            return;
        }
        // No Wayland, evitamos a consulta de posição feita pelo backend do LibGDX.
        long monitor = glfwGetPrimaryMonitor();
        var mode = glfwGetVideoMode(monitor);
        if (mode != null) {
            glfwSetWindowMonitor(handle(), monitor, 0, 0, mode.width(), mode.height(), mode.refreshRate());
        }
    }

    @Override
    public void setWindowed(int width, int height) {
        if (glfwGetPlatform() == GLFW_PLATFORM_WAYLAND) {
            glfwSetWindowMonitor(handle(), 0, 0, 0, width, height, GLFW_DONT_CARE);
        } else {
            Gdx.graphics.setWindowedMode(width, height);
        }
    }
}
