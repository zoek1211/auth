package com.back.global.springDoc;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI(Swagger) 문서 설정.
 *
 * <p>57강: {@code @SecurityScheme} — 문서 전체에 "이 API 는 이런 방식으로 인증한다"를 정의한다.
 * Swagger UI 오른쪽 위에 <b>Authorize</b> 버튼이 생기고, 거기 입력한 값이 {@code Authorization: Bearer <값>} 헤더로 나간다.
 * 어느 API 에 이 방식을 쓸지는 각 컨트롤러의 {@code @SecurityRequirement(name = "bearerAuth")} 가 정한다.
 *
 * <p>56강까지 Swagger UI 에서는 <b>쿠키</b>로만 인증할 수 있었다(같은 출처라 브라우저가 쿠키를 자동으로 붙인다).
 * 이제 앱 방식(헤더)도 시험할 수 있다. 샘플 회원은 apiKey = username(041) 이라 {@code user1} 만 입력하면 된다.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "API 서버",
                version = "beta",
                description = "API 서버 문서입니다."
        )
)
@SecurityScheme(
        name = "bearerAuth",             // 컨트롤러의 @SecurityRequirement(name = ...) 가 이 이름으로 참조한다
        type = SecuritySchemeType.HTTP,  // HTTP 표준 인증 헤더(Authorization) 방식
        scheme = "bearer",               // → "Authorization: Bearer <입력값>" (Swagger UI 가 "Bearer " 를 붙여 준다)
        bearerFormat = "JWT"             // 문서 표시용 설명일 뿐, 검증하지 않는다. 지금은 apiKey 를 넣는다 (JWT 는 3부, 60강~)
)
public class SpringDocConfig {
    @Bean
    public GroupedOpenApi groupApiV1() {
        return GroupedOpenApi.builder()
                .group("apiV1")
                .pathsToMatch("/api/v1/**")
                .build();
    }

    @Bean
    public GroupedOpenApi groupController() {
        return GroupedOpenApi.builder()
                .group("home")
                .pathsToExclude("/api/**")
                .build();
    }
}