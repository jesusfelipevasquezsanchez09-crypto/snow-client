package cc.snow.cosmetics.compat;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

public final class GLFW {
    private GLFW() {
    }

    public static final int GLFW_RELEASE = 0, GLFW_PRESS = 1;
    public static final int GLFW_MOUSE_BUTTON_LEFT = 0, GLFW_MOUSE_BUTTON_RIGHT = 1, GLFW_MOUSE_BUTTON_MIDDLE = 2;

    public static final int GLFW_KEY_UNKNOWN = 0;
    public static final int GLFW_KEY_B = InputConstants.KEY_B;
    public static final int GLFW_KEY_C = InputConstants.KEY_C;
    public static final int GLFW_KEY_J = InputConstants.KEY_J;
    public static final int GLFW_KEY_V = InputConstants.KEY_V;
    public static final int GLFW_KEY_F2 = InputConstants.KEY_F2;
    public static final int GLFW_KEY_LEFT_ALT = InputConstants.KEY_LALT;
    public static final int GLFW_KEY_RIGHT_SHIFT = InputConstants.KEY_RSHIFT;

    public static int glfwGetKey(long window, int key) {
        return key > 0 && InputConstants.isKeyDown(key) ? GLFW_PRESS : GLFW_RELEASE;
    }

    public static int glfwGetMouseButton(long window, int button) {
        var m = Minecraft.getInstance().mouseHandler;
        boolean down = switch (button) {
            case GLFW_MOUSE_BUTTON_LEFT -> m.isLeftPressed();
            case GLFW_MOUSE_BUTTON_RIGHT -> m.isRightPressed();
            case GLFW_MOUSE_BUTTON_MIDDLE -> m.isMiddlePressed();
            default -> false;
        };
        return down ? GLFW_PRESS : GLFW_RELEASE;
    }
}
