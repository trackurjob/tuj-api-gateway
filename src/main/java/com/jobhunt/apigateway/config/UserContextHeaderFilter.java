package com.jobhunt.apigateway.config;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;

public class UserContextHeaderFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return ReactiveSecurityContextHolder.getContext()
                .map(ctx -> ctx.getAuthentication())
                .filter(auth -> auth instanceof JwtAuthenticationToken)
                .cast(JwtAuthenticationToken.class)
                .map(JwtAuthenticationToken::getToken)
                .cast(Jwt.class)
                .defaultIfEmpty(null)
                .flatMap(jwt -> {
                    if (jwt == null)
                        return chain.filter(exchange);

                    String userId = jwt.getSubject();
                    String email = jwt.getClaimAsString("email");
                    String role = jwt.getClaimAsString("role");

                    ServerHttpRequest request = exchange.getRequest().mutate()
                            .header("x-user-Id", userId)
                            .headers(h -> {
                                if (email != null)
                                    h.set("x-user-email", email);
                                if (role != null)
                                    h.set("x-user-role", role);

                            })
                            .build();

                    return chain.filter(exchange.mutate().request(request).build());

                });

    }

    @Override
    public int getOrder() {
        // Run after security has populated the context
        return -1;
    }
}
