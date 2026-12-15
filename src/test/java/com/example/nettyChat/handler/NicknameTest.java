package com.example.nettyChat.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.netty.channel.DefaultChannelId;
import io.netty.channel.embedded.EmbeddedChannel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NicknameTest {
  private static final String GUIDE = "[SERVER] set your nickname: /nick NAME\n";
  private static final String INVALID =
      "[SERVER] invalid nickname: 2-12 letters, digits, _ or -\n";
  private static final String IN_USE = "[SERVER] nickname already in use\n";

  private EmbeddedChannel a;
  private EmbeddedChannel b;

  @BeforeEach
  void connectTwoClients() {
    a = connect();
    b = connect();
  }

  @AfterEach
  void closeAll() {
    a.close();
    b.close();
  }

  @Test
  void connectingSendsGuideOnlyToNewClient() {
    assertEquals(GUIDE, received(a));
    assertEquals(GUIDE, received(b));
  }

  @Test
  void settingNicknameIsAnnouncedAsLogin() {
    clear();

    a.writeInbound("/nick kim");

    assertEquals("[SERVER] your nickname is kim\n", received(a));
    assertEquals("[SERVER] kim login\n", received(b));
  }

  @Test
  void messageBeforeNicknameOnlyGuidesSender() {
    clear();

    a.writeInbound("hello");

    assertEquals(GUIDE, received(a));
    assertEquals("", received(b));
  }

  @Test
  void clientWithoutNicknameStillReceivesMessages() {
    a.writeInbound("/nick kim");
    clear();

    a.writeInbound("hello");

    assertEquals("[kim]hello\n", received(b));
  }

  @Test
  void leavingWithoutNicknameIsNotAnnounced() {
    clear();

    a.close();

    assertEquals("", received(b));
  }

  @ParameterizedTest
  @ValueSource(strings = {"kim", "KIM"})
  void nicknameInUseIsRejected(String name) {
    a.writeInbound("/nick kim");
    clear();

    b.writeInbound("/nick " + name);

    assertEquals(IN_USE, received(b));
    assertEquals("", received(a));
  }

  @Test
  void nicknameIsFreeAfterOwnerLeaves() {
    a.writeInbound("/nick kim");
    a.close();
    clear();

    b.writeInbound("/nick kim");

    assertEquals("[SERVER] your nickname is kim\n", received(b));
  }

  @ParameterizedTest
  @ValueSource(strings = {"/nick", "/nick ", "/nick a", "/nick abcdefghijklm", "/nick kim lee",
      "/nick kim]"})
  void invalidNicknameIsRejected(String command) {
    clear();

    a.writeInbound(command);

    assertEquals(INVALID, received(a));
    assertEquals("", received(b));
  }

  @ParameterizedTest
  @ValueSource(strings = {"SERVER", "server"})
  void reservedNicknameIsRejected(String name) {
    clear();

    a.writeInbound("/nick " + name);

    assertEquals("[SERVER] nickname not allowed\n", received(a));
    assertEquals("", received(b));
  }

  @ParameterizedTest
  @ValueSource(strings = {"ab", "abcdefghijkl", "홍길동", "a_b-1"})
  void nicknameWithinRulesIsAccepted(String name) {
    clear();

    a.writeInbound("/nick " + name);

    assertEquals("[SERVER] your nickname is " + name + "\n", received(a));
  }

  @Test
  void decomposedHangulIsComposed() {
    clear();

    a.writeInbound("/nick 홍길");

    assertEquals("[SERVER] your nickname is 홍길\n", received(a));
  }

  @Test
  void changingNicknameIsAnnouncedAndFreesOldName() {
    a.writeInbound("/nick kim");
    clear();

    a.writeInbound("/nick lee");

    assertEquals("[SERVER] your nickname is lee\n", received(a));
    assertEquals("[SERVER] kim is now lee\n", received(b));

    b.writeInbound("/nick kim");

    assertEquals("[SERVER] your nickname is kim\n", received(b));
  }

  @Test
  void ownNicknameCanChangeOnlyInCase() {
    a.writeInbound("/nick kim");
    clear();

    a.writeInbound("/nick Kim");

    assertEquals("[SERVER] your nickname is Kim\n", received(a));
    assertEquals("[SERVER] kim is now Kim\n", received(b));

    b.writeInbound("/nick kim");

    assertEquals(IN_USE, received(b));
  }

  @Test
  void sameNicknameAgainIsNotAnnounced() {
    a.writeInbound("/nick kim");
    clear();

    a.writeInbound("/nick kim");

    assertEquals("[SERVER] your nickname is kim\n", received(a));
    assertEquals("", received(b));
  }

  @Test
  void rejectedChangeKeepsCurrentNickname() {
    a.writeInbound("/nick kim");
    clear();

    a.writeInbound("/nick x");
    a.writeInbound("hello");

    assertEquals(INVALID, received(a));
    assertEquals("[kim]hello\n", received(b));
  }

  @ParameterizedTest
  @ValueSource(strings = {"/nik lee", "/help", "/nickname lee", "/NICK lee", "/"})
  void unknownCommandIsNotBroadcast(String command) {
    a.writeInbound("/nick kim");
    clear();

    a.writeInbound(command);

    assertEquals("[SERVER] unknown command\n", received(a));
    assertEquals("", received(b));
  }

  private void clear() {
    received(a);
    received(b);
  }

  private static String received(EmbeddedChannel channel) {
    StringBuilder text = new StringBuilder();
    for (Object out = channel.readOutbound(); out != null; out = channel.readOutbound()) {
      text.append(out);
    }
    return text.toString();
  }

  private static EmbeddedChannel connect() {
    return new EmbeddedChannel(DefaultChannelId.newInstance(), new ServerHandler());
  }
}
