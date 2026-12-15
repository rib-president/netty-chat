package com.example.nettyChat.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.DefaultChannelId;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ServerInitializerTest {
  private EmbeddedChannel sender;
  private EmbeddedChannel receiver;

  @BeforeEach
  void connectTwoClients() {
    sender = connect();
    receiver = connect();
    send("/nick kim\n");
    received(sender);
    received(receiver);
  }

  @AfterEach
  void closeAll() {
    sender.close();
    receiver.close();
  }

  @Test
  void lineSplitAcrossPacketsIsOneMessage() {
    send("hel");
    assertEquals("", received(receiver));

    send("lo\r\n");

    assertEquals("[kim]hello\n", received(receiver));
  }

  @Test
  void linesInOnePacketAreSeparateMessages() {
    send("one\r\ntwo\n");

    assertEquals("[kim]one\n[kim]two\n", received(receiver));
  }

  @Test
  void multiByteCharacterSplitAcrossPacketsIsKept() {
    byte[] bytes = "안녕\n".getBytes(StandardCharsets.UTF_8);

    sender.writeInbound(Unpooled.copiedBuffer(Arrays.copyOfRange(bytes, 0, 4)));
    sender.writeInbound(Unpooled.copiedBuffer(Arrays.copyOfRange(bytes, 4, bytes.length)));

    assertEquals("[kim]안녕\n", received(receiver));
  }

  @Test
  void emptyLineIsIgnored() {
    send("\r\n\n");

    assertEquals("", received(receiver));
    assertEquals("", received(sender));
  }

  @Test
  void lineAtLimitIsDelivered() {
    String line = "a".repeat(1024);

    send(line + "\n");

    assertEquals("[kim]" + line + "\n", received(receiver));
  }

  @Test
  void lineAtLimitIsDeliveredWhenDelimiterIsSplit() {
    String line = "a".repeat(1024);

    send(line + "\r");
    send("\n");

    assertEquals("[kim]" + line + "\n", received(receiver));
    assertEquals("", received(sender));
  }

  @Test
  void tooLongLineIsReportedOnceWhenSplit() {
    send("a".repeat(1025));
    send("a".repeat(2000) + "\r");
    send("\nnext\n");

    assertEquals("[SERVER] message too long\n", received(sender));
    assertEquals("[kim]next\n", received(receiver));
  }

  @Test
  void tooLongLineIsDroppedAndConnectionStaysOpen() {
    send("a".repeat(1025) + "\nnext\n");

    assertEquals("[SERVER] message too long\n", received(sender));
    assertEquals("[kim]next\n", received(receiver));
    assertTrue(sender.isOpen());
  }

  private void send(String text) {
    sender.writeInbound(Unpooled.copiedBuffer(text, StandardCharsets.UTF_8));
  }

  private static String received(EmbeddedChannel channel) {
    StringBuilder text = new StringBuilder();
    for (ByteBuf buf = channel.readOutbound(); buf != null; buf = channel.readOutbound()) {
      text.append(buf.toString(StandardCharsets.UTF_8));
      buf.release();
    }
    return text.toString();
  }

  private static EmbeddedChannel connect() {
    return new EmbeddedChannel(DefaultChannelId.newInstance(), new ServerInitializer());
  }
}
