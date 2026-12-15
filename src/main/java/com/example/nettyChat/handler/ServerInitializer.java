package com.example.nettyChat.handler;

import io.netty.buffer.ByteBuf;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPipeline;
import io.netty.handler.codec.LineBasedFrameDecoder;
import io.netty.handler.codec.TooLongFrameException;
import io.netty.handler.codec.string.StringDecoder;
import io.netty.handler.codec.string.StringEncoder;
import java.nio.charset.StandardCharsets;

public class ServerInitializer extends ChannelInitializer<Channel> {
  private static final int MAX_LINE_BYTES = 1024;

  @Override
  protected void initChannel(Channel ch) {
    ChannelPipeline pipeline = ch.pipeline();
    pipeline.addLast(new LineDecoder());
    pipeline.addLast(new StringDecoder(StandardCharsets.UTF_8));
    pipeline.addLast(new StringEncoder(StandardCharsets.UTF_8));
    pipeline.addLast(new ServerHandler());
  }

  // 줄 끝이 아직 안 왔으면 상위 클래스는 먼저 온 \r도 길이에 넣는다. 그래서 1바이트 여유를 주고 줄 길이는 여기서 잰다.
  private static class LineDecoder extends LineBasedFrameDecoder {
    LineDecoder() {
      super(MAX_LINE_BYTES + 1);
    }

    @Override
    protected Object decode(ChannelHandlerContext ctx, ByteBuf buffer) throws Exception {
      ByteBuf line = (ByteBuf) super.decode(ctx, buffer);
      if(line != null && line.readableBytes() > MAX_LINE_BYTES) {
        line.release();
        ctx.fireExceptionCaught(new TooLongFrameException("line exceeds " + MAX_LINE_BYTES + " bytes"));
        return null;
      }
      return line;
    }
  }
}
