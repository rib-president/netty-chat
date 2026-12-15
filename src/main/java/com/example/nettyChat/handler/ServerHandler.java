package com.example.nettyChat.handler;

import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.group.ChannelGroup;
import io.netty.channel.group.DefaultChannelGroup;
import io.netty.handler.codec.TooLongFrameException;
import io.netty.util.concurrent.GlobalEventExecutor;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public class ServerHandler extends ChannelInboundHandlerAdapter {
  private static final ChannelGroup channelGroup = new DefaultChannelGroup(GlobalEventExecutor.INSTANCE);
  // 접속마다 이벤트 루프가 달라서, 이름 확인과 차지를 add 한 번으로 한다.
  private static final Set<String> usedNicknames = ConcurrentHashMap.newKeySet();

  private static final String NICK_COMMAND = "/nick";
  private static final Pattern NICKNAME_PATTERN = Pattern.compile("[가-힣a-zA-Z0-9_-]{2,12}");
  // 이 이름을 허용하면 메시지가 서버 알림과 똑같이 보인다.
  private static final String RESERVED_NICKNAME = "server";

  private String nickname;

  @Override
  public void channelRegistered(ChannelHandlerContext ctx) throws Exception {
    Channel newChannel = ctx.channel();
    System.out.println("[channelRegistered] :".concat(newChannel.remoteAddress().toString()));
    channelGroup.add(newChannel);
  }

  @Override
  public void channelActive(ChannelHandlerContext ctx) throws Exception {
    Channel newChannel = ctx.channel();
    System.out.println("[New Client] remote address - ".concat(newChannel.remoteAddress().toString()));
    sendGuide(newChannel);
  }

  @Override
  public void channelUnregistered(ChannelHandlerContext ctx) throws Exception {
    Channel oldChannel = ctx.channel();
    System.out.println("[channelUnregistered] :".concat(oldChannel.remoteAddress().toString()));
    channelGroup.remove(oldChannel);

    if(nickname != null) {
      // 이름을 먼저 놓으면 같은 이름의 새 입장 알림이 이 퇴장 알림보다 먼저 갈 수 있다.
      sendToOthers(oldChannel, serverLine(nickname.concat(" logout")));
      usedNicknames.remove(toKey(nickname));
    }
  }

  @Override
  public void channelRead(ChannelHandlerContext ctx, Object msg) {
    String message = (String) msg;
    if(message.isEmpty()) {
      return;
    }
    System.out.println("[channelRead] :" + message);
    Channel msgSender = ctx.channel();

    if(message.equals(NICK_COMMAND) || message.startsWith(NICK_COMMAND.concat(" "))) {
      changeNickname(msgSender, message.substring(NICK_COMMAND.length()).strip());
    } else if(message.startsWith("/")) {
      msgSender.writeAndFlush(serverLine("unknown command"));
    } else if(nickname == null) {
      sendGuide(msgSender);
    } else {
      sendToOthers(msgSender, "[".concat(nickname).concat("]").concat(message).concat("\n"));
    }
  }

  @Override
  public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
    if(cause instanceof TooLongFrameException) {
      ctx.writeAndFlush(serverLine("message too long"));
      return;
    }
    cause.printStackTrace();
    ctx.close();
  }

  private void changeNickname(Channel channel, String requested) {
    // 같은 한글도 자모가 나뉜 채로 올 수 있어 합친 뒤 비교한다.
    String newNickname = Normalizer.normalize(requested, Normalizer.Form.NFC);
    String newKey = toKey(newNickname);
    if(!NICKNAME_PATTERN.matcher(newNickname).matches()) {
      channel.writeAndFlush(serverLine("invalid nickname: 2-12 letters, digits, _ or -"));
      return;
    }
    if(newKey.equals(RESERVED_NICKNAME)) {
      channel.writeAndFlush(serverLine("nickname not allowed"));
      return;
    }

    String oldNickname = nickname;
    String oldKey = oldNickname == null ? null : toKey(oldNickname);
    if(!newKey.equals(oldKey) && !usedNicknames.add(newKey)) {
      channel.writeAndFlush(serverLine("nickname already in use"));
      return;
    }

    nickname = newNickname;
    System.out.println("[nickname] :" + channel.remoteAddress() + " "
        + (oldNickname == null ? "" : oldNickname + " -> ") + newNickname);
    channel.writeAndFlush(serverLine("your nickname is ".concat(newNickname)));
    if(oldNickname == null) {
      sendToOthers(channel, serverLine(newNickname.concat(" login")));
    } else if(!newNickname.equals(oldNickname)) {
      sendToOthers(channel, serverLine(oldNickname.concat(" is now ").concat(newNickname)));
    }
    if(oldKey != null && !newKey.equals(oldKey)) {
      usedNicknames.remove(oldKey);
    }
  }

  private static void sendGuide(Channel channel) {
    channel.writeAndFlush(serverLine("set your nickname: /nick NAME"));
  }

  private static void sendToOthers(Channel sender, String line) {
    for(Channel channel : channelGroup) {
      if(channel != sender) {
        channel.writeAndFlush(line);
      }
    }
  }

  private static String serverLine(String text) {
    return "[SERVER] ".concat(text).concat("\n");
  }

  private static String toKey(String nickname) {
    return nickname.toLowerCase(Locale.ROOT);
  }
}
