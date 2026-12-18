package first.carbon.client;

import org.lwjgl.opengl.GL20C;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

public final class ShaderSource {
    private ShaderSource() {}

    // Match vanilla's null-terminated upload to avoid crashes on AMD OpenGL drivers (MC-223021).
    public static void upload(int shader, String source) {
        ByteBuffer encoded = MemoryUtil.memUTF8(source, true);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            long strings = stack.pointers(MemoryUtil.memAddress(encoded)).address();
            GL20C.nglShaderSource(shader, 1, strings, 0L);
        } finally {
            MemoryUtil.memFree(encoded);
        }
    }
}
