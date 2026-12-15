package com.example.nettyChat.handler;

import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.group.ChannelGroup;
import io.netty.channel.group.DefaultChannelGroup;
import io.netty.handler.codec.TooLongFrameException;
import io.netty.util.concurrent.GlobalEventExecutor;

import java.util.List;

public class ServerHandler extends ChannelInboundHandlerAdapter {
  private static final ChannelGroup channelGroup = new DefaultChannelGroup(GlobalEventExecutor.INSTANCE);

  @Override
  public void channelRegistered(ChannelHandlerContext ctx) throws Exception {
    Channel newChannel = ctx.channel();
    System.out.println("[channelRegistered] :".concat(newChannel.remoteAddress().toString()));

    for(Channel channel : channelGroup) {
      channel.writeAndFlush("[SERVER] ".concat(newChannel.remoteAddress().toString()).concat(" login"));
    }
    channelGroup.add(newChannel);
  }

  @Override
  public void channelActive(ChannelHandlerContext ctx) throws Exception {
    Channel newChannel = ctx.channel();
    System.out.println("[New Client] remote address - ".concat(newChannel.remoteAddress().toString()));
  }

  @Override
  public void channelUnregistered(ChannelHandlerContext ctx) throws Exception {
    Channel oldChannel = ctx.channel();
    System.out.println("[channelUnregistered] :".concat(oldChannel.remoteAddress().toString()));

    for(Channel channel : channelGroup) {
      channel.writeAndFlush("[SERVER] ".concat(oldChannel.remoteAddress().toString())
          .concat(" logout"));
      channelGroup.remove(oldChannel);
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
    for(Channel channel : channelGroup) {
      if(channel == msgSender) {
        continue;
      }
      channel.writeAndFlush("[".concat(msgSender.remoteAddress().toString())
          .concat("]")
          .concat(message)
          .concat("\n"));
    }

//    // broadcast the message to all connected clients except the sender
//    ctx.channel().parent().writeAndFlush("[" + ctx.channel().remoteAddress()
//    + "]: " + message + "\n");
  }

  @Override
  public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
    if(cause instanceof TooLongFrameException) {
      ctx.writeAndFlush("[SERVER] message too long\n");
      return;
    }
    cause.printStackTrace();
    ctx.close();
  }
}
