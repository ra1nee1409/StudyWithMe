package com.studywithme.config;

import com.studywithme.chat.mongo.CuocTroChuyenMongo;
import com.studywithme.repository.mongo.CuocTroChuyenMongoRepository;
import com.studywithme.security.CustomUserDetailsService;
import com.studywithme.security.JwtTokenProvider;
import com.studywithme.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import java.security.Principal;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Cấu hình WebSocket STOMP cho phân hệ Nhắn tin Realtime 0s delay (WBS 4.1)
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private static final Pattern USER_TOPIC_PATTERN = Pattern.compile("^/topic/users/(\\d+)(?:/.*)?$");
    private static final Pattern CONV_TOPIC_PATTERN = Pattern.compile("^/topic/conversations/([^/]+)(?:/.*)?$");

    private final String[] allowedOrigins;
    private final JwtTokenProvider jwtTokenProvider;
    private final CustomUserDetailsService customUserDetailsService;
    private final CuocTroChuyenMongoRepository cuocTroChuyenMongoRepository;

    public WebSocketConfig(
            @Value("${app.cors.allowed-origins:http://localhost:8080,http://127.0.0.1:8080}") List<String> allowedOrigins,
            JwtTokenProvider jwtTokenProvider,
            CustomUserDetailsService customUserDetailsService,
            CuocTroChuyenMongoRepository cuocTroChuyenMongoRepository) {
        this.allowedOrigins = allowedOrigins.toArray(new String[0]);
        this.jwtTokenProvider = jwtTokenProvider;
        this.customUserDetailsService = customUserDetailsService;
        this.cuocTroChuyenMongoRepository = cuocTroChuyenMongoRepository;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        config.enableSimpleBroker("/topic", "/queue");
        config.setApplicationDestinationPrefixes("/app");
        config.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws-chat")
                .setAllowedOriginPatterns(allowedOrigins)
                .withSockJS();

        registry.addEndpoint("/ws-chat")
                .setAllowedOriginPatterns(allowedOrigins);
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (accessor == null || accessor.getCommand() == null) {
                    return message;
                }

                if (StompCommand.CONNECT.equals(accessor.getCommand())) {
                    if (accessor.getUser() == null) {
                        String authHeader = accessor.getFirstNativeHeader("Authorization");
                        if (StringUtils.hasText(authHeader) && authHeader.startsWith("Bearer ")) {
                            String jwt = authHeader.substring(7).trim();
                            if (jwtTokenProvider.validateToken(jwt)) {
                                Long userId = jwtTokenProvider.getUserIdFromJWT(jwt);
                                UserDetails userDetails = customUserDetailsService.loadUserById(userId);
                                if (userDetails.isEnabled() && userDetails.isAccountNonLocked()
                                        && jwtTokenProvider.matchesPasswordFingerprint(jwt, userDetails.getPassword())) {
                                    UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                                            userDetails, null, userDetails.getAuthorities());
                                    accessor.setUser(auth);
                                }
                            }
                        }
                    }
                    if (extractUserId(accessor.getUser()) == null) {
                        throw new AccessDeniedException("Yêu cầu đăng nhập hợp lệ để kết nối WebSocket.");
                    }
                } else if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
                    Long currentUserId = extractUserId(accessor.getUser());
                    if (currentUserId == null) {
                        throw new AccessDeniedException("Chưa xác thực phiên WebSocket.");
                    }
                    String destination = accessor.getDestination();
                    if (!isSubscriptionAllowed(currentUserId, destination)) {
                        throw new AccessDeniedException("Không có quyền đăng ký kênh WebSocket: " + destination);
                    }
                } else if (StompCommand.SEND.equals(accessor.getCommand())) {
                    // Mọi tin nhắn và thông báo đều phát từ server qua REST API; chặn client gửi thẳng vào broker
                    String destination = accessor.getDestination();
                    if (destination == null || destination.startsWith("/topic/") || destination.startsWith("/queue/")
                            || !destination.startsWith("/app/")) {
                        throw new AccessDeniedException("Không được phép gửi trực tiếp lên kênh WebSocket: " + destination);
                    }
                }
                return message;
            }
        });
    }

    private Long extractUserId(Principal principal) {
        if (principal instanceof Authentication auth && auth.getPrincipal() instanceof UserPrincipal up) {
            return up.getId();
        }
        return null;
    }

    private boolean isSubscriptionAllowed(Long currentUserId, String destination) {
        if (!StringUtils.hasText(destination)) {
            return false;
        }
        if (destination.startsWith("/user/")) {
            return true;
        }
        Matcher userMatcher = USER_TOPIC_PATTERN.matcher(destination);
        if (userMatcher.matches()) {
            return Objects.equals(currentUserId, Long.parseLong(userMatcher.group(1)));
        }
        Matcher convMatcher = CONV_TOPIC_PATTERN.matcher(destination);
        if (convMatcher.matches()) {
            String convId = convMatcher.group(1);
            try {
                CuocTroChuyenMongo conv = cuocTroChuyenMongoRepository.findById(convId).orElse(null);
                return conv != null && (Objects.equals(currentUserId, conv.getNguoiDung1Id())
                        || Objects.equals(currentUserId, conv.getNguoiDung2Id()));
            } catch (Exception ex) {
                return false;
            }
        }
        return false;
    }
}
