package ru.coursework.messenger.common;

import java.io.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FrameCodecTest {
    @Test
    void preservesUnicodeTabsNewlinesAndEmptyFields() throws Exception {
        var bytes = new ByteArrayOutputStream();
        FrameCodec.write(new DataOutputStream(bytes), Packet.of("SEND", "general", "Привет\n\t🌍", ""));
        var result = FrameCodec.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
        assertEquals("SEND", result.command());
        assertEquals(java.util.List.of("general", "Привет\n\t🌍", ""), result.fields());
    }

    @Test
    void handlesFragmentedAndCoalescedFrames() throws Exception {
        var bytes = new ByteArrayOutputStream();
        var out = new DataOutputStream(bytes);
        FrameCodec.write(out, Packet.of("LOBBIES"));
        FrameCodec.write(out, Packet.of("JOIN", "study"));
        InputStream fragmented = new FilterInputStream(new ByteArrayInputStream(bytes.toByteArray())) {
            @Override public int read(byte[] b, int off, int len) throws IOException {
                return super.read(b, off, Math.min(len, 1));
            }
        };
        var in = new DataInputStream(fragmented);
        assertEquals("LOBBIES", FrameCodec.read(in).command());
        assertEquals("study", FrameCodec.read(in).field(0));
    }

    @Test
    void rejectsInvalidLengthsBeforeAllocation() throws Exception {
        for (int size : new int[] {-1, 0, 16_385, Integer.MAX_VALUE}) {
            var bytes = new ByteArrayOutputStream();
            new DataOutputStream(bytes).writeInt(size);
            assertThrows(ProtocolException.class, () -> FrameCodec.read(
                    new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()))));
        }
    }

    @Test
    void rejectsInvalidUtf8Base64AndTruncation() throws Exception {
        for (byte[] content : new byte[][] {{(byte) 0xff}, "SEND\t%%%".getBytes(),
                "SEND\t/w==".getBytes(), "lowercase".getBytes()}) {
            var bytes = new ByteArrayOutputStream();
            var out = new DataOutputStream(bytes);
            out.writeInt(content.length); out.write(content);
            assertThrows(ProtocolException.class, () -> FrameCodec.read(
                    new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()))));
        }
        assertThrows(EOFException.class, () -> FrameCodec.read(
                new DataInputStream(new ByteArrayInputStream(new byte[] {0, 0, 0, 4, 65}))));
    }
}
