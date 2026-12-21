package pl.skidam.automodpack_core.netty;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.epoll.EpollEventLoopGroup;
import io.netty.channel.epoll.EpollServerSocketChannel;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import pl.skidam.automodpack_core.GlobalVariables;
import pl.skidam.automodpack_core.config.ConfigTools;
import pl.skidam.automodpack_core.utils.CustomThreadFactoryBuilder;
import pl.skidam.automodpack_core.utils.Ip;

public class HttpServer {

    private EventLoopGroup eventLoopGroup;
    private Channel channel;

    public void start() throws Exception {
        int port = GlobalVariables.config.hostPort;

        // Configure the server
        eventLoopGroup = System.getProperty("os.name").toLowerCase().contains("linux") ?
            new EpollEventLoopGroup(1, new CustomThreadFactoryBuilder()
                .setNameFormat("AutoModpack Epoll Server IO #%d")
                .setDaemon(true)
                .build()) :
            new NioEventLoopGroup(1, new CustomThreadFactoryBuilder()
                .setNameFormat("AutoModpack Server IO #%d")
                .setDaemon(true)
                .build());

        try {
            ServerBootstrap b = new ServerBootstrap();
            b.group(eventLoopGroup)
                .channel(System.getProperty("os.name").toLowerCase().contains("linux") ?
                    EpollServerSocketChannel.class : NioServerSocketChannel.class)
                .childHandler(new ChannelInitializer<Channel>() {
                    @Override
                    protected void initChannel(Channel ch) {
                        ch.pipeline()
                            .addLast(new HttpServerCodec())
                            .addLast(new HttpObjectAggregator(65536))
                            .addLast(new HttpServerHandler());
                    }
                })
                .option(ChannelOption.SO_BACKLOG, 128)
                .childOption(ChannelOption.SO_KEEPALIVE, true);

            // Bind and start to accept incoming connections
            channel = b.bind(port).sync().channel();

            GlobalVariables.LOGGER.info("HTTP server started on port {}", port);

            // Update IP addresses if needed
            String publicIp = Ip.getPublic();
            if (publicIp != null && !publicIp.isEmpty()) {
                GlobalVariables.config.hostIp = publicIp;
                ConfigTools.saveConfig();
                GlobalVariables.LOGGER.info("Setting Host IP to {}", publicIp);
            }

            String localIp = Ip.getLocal();
            if (localIp != null && !localIp.isEmpty()) {
                GlobalVariables.config.hostIp = localIp; // Use hostIp instead of hostLocalIp
                ConfigTools.saveConfig();
                GlobalVariables.LOGGER.info("Setting Host local IP to {}", localIp);
            }

        } catch (Exception e) {
            GlobalVariables.LOGGER.error("Failed to start HTTP server", e);
            stop();
            throw e;
        }
    }

    public void stop() throws Exception {
        if (channel != null) {
            channel.close().sync();
        }
        if (eventLoopGroup != null) {
            eventLoopGroup.shutdownGracefully().sync();
        }
    }
}
