package pl.skidam.automodpack_core.netty;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.*;
import pl.skidam.automodpack_core.GlobalVariables;
import pl.skidam.automodpack_core.modpack.ModpackContent;
import pl.skidam.automodpack_core.utils.CustomFileUtils;
import pl.skidam.automodpack_core.utils.ModpackContentTools;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static io.netty.handler.codec.http.HttpResponseStatus.*;
import static io.netty.handler.codec.http.HttpVersion.HTTP_1_1;

public class HttpServerHandler extends SimpleChannelInboundHandler<HttpObject> {

    private static final String CONTENT_TYPE = HttpHeaderNames.CONTENT_TYPE.toString();
    private static final String CONTENT_LENGTH = HttpHeaderNames.CONTENT_LENGTH.toString();
    private static final String CONNECTION = HttpHeaderNames.CONNECTION.toString();
    private static final String KEEP_ALIVE = HttpHeaderValues.KEEP_ALIVE.toString();

    @Override
    public void channelReadComplete(ChannelHandlerContext ctx) {
        ctx.flush();
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, HttpObject msg) {
        if (msg instanceof HttpRequest) {
            HttpRequest req = (HttpRequest) msg;

            if (HttpUtil.is100ContinueExpected(req)) {
                ctx.write(new DefaultFullHttpResponse(HTTP_1_1, CONTINUE));
            }

            boolean keepAlive = HttpUtil.isKeepAlive(req);
            FullHttpResponse response = null;

            try {
                response = handleRequest(req);
            } catch (Exception e) {
                GlobalVariables.LOGGER.error("Error handling request", e);
                response = createErrorResponse(INTERNAL_SERVER_ERROR, "Internal Server Error");
            }

            if (keepAlive) {
                response.headers().set(CONNECTION, KEEP_ALIVE);
            }

            ctx.write(response);

            if (!keepAlive) {
                ctx.writeAndFlush(response).addListener(future -> ctx.close());
            }
        }
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        cause.printStackTrace();
        ctx.close();
    }

    private FullHttpResponse handleRequest(HttpRequest request) throws Exception {
        String uri = request.uri();
        String[] parts = uri.split("/");

        if (parts.length < 2) {
            return createErrorResponse(BAD_REQUEST, "Invalid request");
        }

        String endpoint = parts[1];

        switch (endpoint) {
            case "ping":
                return createSuccessResponse("pong");

            case "modpack":
                if (parts.length < 3) {
                    return createErrorResponse(BAD_REQUEST, "Invalid modpack request");
                }
                String modpackName = decodePath(parts[2]);
                return handleModpackRequest(modpackName, request);

            case "file":
                if (parts.length < 4) {
                    return createErrorResponse(BAD_REQUEST, "Invalid file request");
                }
                String fileModpackName = decodePath(parts[2]);
                String encodedFilePath = String.join("/", parts).substring(parts[0].length() + parts[1].length() + parts[2].length() + 3);
                String filePath = decodePath(encodedFilePath);
                return handleFileRequest(fileModpackName, filePath, request);

            default:
                return createErrorResponse(NOT_FOUND, "Unknown endpoint");
        }
    }

    private FullHttpResponse handleModpackRequest(String modpackName, HttpRequest request) {
        Optional<Path> optionalPath = ModpackContentTools.getModpackContentFile(modpackName);
        if (!optionalPath.isPresent()) {
            return createErrorResponse(NOT_FOUND, "Modpack not found");
        }

        Path modpackContentFile = optionalPath.get();
        for (ModpackContent content : GlobalVariables.modpack.modpacks.values()) {
            if (content.getModpackPath().getFileName().toString().equals(modpackName)) {
                try {
                    byte[] bytes = Files.readAllBytes(modpackContentFile);
                    return createSuccessResponse(bytes);
                } catch (IOException e) {
                    GlobalVariables.LOGGER.error("Error reading modpack content file", e);
                    return createErrorResponse(INTERNAL_SERVER_ERROR, "Error reading modpack content file");
                }
            }
        }

        return createErrorResponse(NOT_FOUND, "Modpack not found");
    }

    private FullHttpResponse handleFileRequest(String modpackName, String filePath, HttpRequest request) {
        Optional<Path> optionalPath = ModpackContentTools.getModpackPath(modpackName);
        if (!optionalPath.isPresent()) {
            return createErrorResponse(NOT_FOUND, "Modpack not found");
        }

        Path selectedModpackRoot = Paths.get(GlobalVariables.config.selectedModpackDir).toAbsolutePath().normalize();
        Path modpackPath = optionalPath.get().toAbsolutePath().normalize();
        if (!modpackPath.startsWith(selectedModpackRoot)) {
            return createErrorResponse(BAD_REQUEST, "Invalid modpack path");
        }
        String sha1 = request.headers().get("sha1");
        
        if (sha1 == null || sha1.trim().isEmpty()) {
            return createErrorResponse(BAD_REQUEST, "Missing sha1 header");
        }

        Path file = modpackPath.resolve(filePath).normalize();
        if (!file.startsWith(modpackPath)) {
            return createErrorResponse(BAD_REQUEST, "Invalid file path");
        }
        if (!Files.isRegularFile(file)) {
            return createErrorResponse(NOT_FOUND, "File not found");
        }

        try {
            String actualSha1 = CustomFileUtils.getHash(file, "SHA-1").orElse("");
            if (!sha1.equals(actualSha1)) {
                return createErrorResponse(BAD_REQUEST, "Invalid sha1");
            }

            byte[] bytes = Files.readAllBytes(file);
            return createSuccessResponse(bytes);
        } catch (IOException e) {
            GlobalVariables.LOGGER.error("Error reading file", e);
            return createErrorResponse(INTERNAL_SERVER_ERROR, "Error reading file");
        }
    }

    private FullHttpResponse createSuccessResponse(String content) {
        byte[] bytes = content.getBytes();
        FullHttpResponse response = new DefaultFullHttpResponse(HTTP_1_1, OK);
        response.headers().set(CONTENT_TYPE, "text/plain; charset=UTF-8");
        response.headers().set(CONTENT_LENGTH, bytes.length);
        response.content().writeBytes(bytes);
        return response;
    }

    private FullHttpResponse createSuccessResponse(byte[] content) {
        FullHttpResponse response = new DefaultFullHttpResponse(HTTP_1_1, OK);
        response.headers().set(CONTENT_TYPE, "application/octet-stream");
        response.headers().set(CONTENT_LENGTH, content.length);
        response.content().writeBytes(content);
        return response;
    }

    private FullHttpResponse createErrorResponse(HttpResponseStatus status, String message) {
        byte[] bytes = message.getBytes();
        FullHttpResponse response = new DefaultFullHttpResponse(HTTP_1_1, status);
        response.headers().set(CONTENT_TYPE, "text/plain; charset=UTF-8");
        response.headers().set(CONTENT_LENGTH, bytes.length);
        response.content().writeBytes(bytes);
        return response;
    }

    private static String decodePath(String path) throws IOException {
        return URLDecoder.decode(path.replace("+", "%2B"), StandardCharsets.UTF_8.name());
    }
}
