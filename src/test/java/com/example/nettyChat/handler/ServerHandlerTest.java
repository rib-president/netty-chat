package com.example.nettyChat.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.netty.channel.DefaultChannelId;
import io.netty.channel.embedded.EmbeddedChannel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ServerHandlerTest {
  private EmbeddedChannel sender;
  private EmbeddedChannel receiver;

  @BeforeEach
  void connectTwoClients() {
    sender = connect();
    receiver = connect();
    sender.releaseOutbound();
    receiver.releaseOutbound();
    sender.writeInbound("/nick kim");
    receiver.writeInbound("/nick lee");
  }

  @AfterEach
  void closeAll() {
    sender.close();
    receiver.close();
  }

  @Test
  void messageGoesToOthersButNotToSender() {
    sender.releaseOutbound();
    receiver.releaseOutbound();

    sender.writeInbound("hello");

    assertEquals("[kim]hello\n", receiver.readOutbound());
    assertNull(sender.readOutbound());
  }

  @Test
  void loginNoticeIsSentWithoutWaitingForNextMessage() {
    assertEquals("[SERVER] your nickname is kim\n", sender.readOutbound());
    assertEquals("[SERVER] lee login\n", sender.readOutbound());
    assertNull(sender.readOutbound());
  }

  @Test
  void logoutNoticeIsSentWithoutWaitingForNextMessage() {
    sender.releaseOutbound();

    receiver.close();

    assertEquals("[SERVER] lee logout\n", sender.readOutbound());
  }

  // EmbeddedChannel의 기본 id는 모두 같아서 ChannelGroup이 한 채널로 본다.
  private static EmbeddedChannel connect() {
    return new EmbeddedChannel(DefaultChannelId.newInstance(), new ServerHandler());
  }
}
