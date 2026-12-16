package com.back.standard.util;

import com.back.global.app.AppConfig;
import com.back.global.rsData.RsData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jackson.JacksonComponentModule;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import tools.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link Ut.json} 테스트. (126강, 강의에 없는 테스트)
 *
 * <p>126강(094)에는 {@code Ut.json} 이 {@code new ObjectMapper()} 를 스스로 만들어 스프링 없이 실행되는 순수 단위 테스트였다.
 * 127강: 스프링 부트의 ObjectMapper 를 쓰므로 <b>스프링이 떠야</b> 동작한다 → {@code @SpringBootTest}.
 * (스프링 없이 부르면 아무도 {@code Ut.json.objectMapper} 를 넣지 않아 null → NPE. JacksonException 이 아니라서 기본값으로 숨겨지지 않는다)
 */
@ActiveProfiles("test")
@SpringBootTest
public class UtTest {
    @Autowired
    private ObjectMapper springObjectMapper; // 스프링 부트가 만든 ObjectMapper 빈 (spring.jackson.* 설정이 적용된 것)
    @Autowired
    private AppConfig appConfig;

    @Test
    @DisplayName("Ut.json.toString(RsData) — 필터·시큐리티 핸들러가 쓰는 오류 JSON 모양 (126강)")
    void t1() {
        String json = Ut.json.toString(new RsData<Void>("401-1", "로그인 후 이용해주세요."));

        // 레코드 컴포넌트 순서대로, statusCode 는 @JsonIgnore 로 빠진다
        assertThat(json).isEqualTo("{\"resultCode\":\"401-1\",\"msg\":\"로그인 후 이용해주세요.\",\"data\":null}");
    }

    @Test
    @DisplayName("따옴표·역슬래시·줄바꿈은 이스케이프된다 — 문자열 템플릿이 못 하던 일 (125~126강)")
    void t2() {
        String json = Ut.json.toString(Map.of("msg", "\"a\" \\ \n"));

        assertThat(json).isEqualTo("{\"msg\":\"\\\"a\\\" \\\\ \\n\"}");
    }

    @Test
    @DisplayName("직렬화할 수 없는 객체(자기 자신을 담은 Map)면 기본값, 기본값을 안 주면 null (126강)")
    void t3() {
        // 자기 자신을 담은 Map → JSON 으로 끝없이 중첩된다. Jackson 3 은 중첩 깊이 제한(기본 500)을 넘으면 StreamConstraintsException(JacksonException 의 한 종류)
        // (참고: Jackson 2 에서는 속성이 없는 new Object() 도 실패했지만, Jackson 3 은 FAIL_ON_EMPTY_BEANS 기본값이 꺼져 "{}" 가 된다)
        Map<String, Object> selfReferencing = new HashMap<>();
        selfReferencing.put("self", selfReferencing);

        assertThat(Ut.json.toString(selfReferencing, "{}")).isEqualTo("{}");
        assertThat(Ut.json.toString(selfReferencing)).isNull();
    }

    @Test
    @DisplayName("Ut.json 의 ObjectMapper 는 스프링 부트가 만든 것이고, AppConfig 가 자기 컨텍스트의 빈을 넣어 준다 (127강)")
    void t4() {
        // ① 지금 들어 있는 것은 스프링 부트가 만든(spring.jackson.* 이 적용된) ObjectMapper 다.
        //    부트는 자기 모듈(JacksonComponentModule 등)을 등록해 두고, new ObjectMapper() 에는 등록된 모듈이 하나도 없다 (126강 상태)
        assertThat(Ut.json.objectMapper.registeredModules())
                .extracting(module -> module.getRegistrationId().toString())
                .contains(JacksonComponentModule.class.getName());

        // ② "이 컨텍스트의 빈과 같은 객체" 는 AppConfig 가 넣어 준 직후에만 보장된다.
        //    함정(097 에서 발견): 테스트 실행 중 스프링 컨텍스트가 둘(@AutoConfigureMockMvc 유무) 생기고, static 칸은 JVM 에 하나라
        //    나중에 만들어진 컨텍스트의 ObjectMapper 가 남는다. 096 처럼 곧바로 isSameAs 를 보면 테스트 순서에 따라 실패한다.
        appConfig.postConstruct(); // 스프링이 시작할 때 불러 주는 메서드를 직접 한 번 더
        assertThat(Ut.json.objectMapper).isSameAs(springObjectMapper);
    }

    @Test
    @DisplayName("standard 패키지는 이 앱(com.back.global·domain)도 스프링도 import 하지 않는다 — 다른 프로젝트로 그대로 가져갈 수 있게 (66·127강)")
    void t5() throws Exception {
        // 컴파일된 클래스가 아니라 소스의 import 줄을 본다: "무엇을 아는가" 가 가장 잘 드러나는 곳
        try (var paths = Files.walk(Path.of("src/main/java/com/back/standard"))) {
            List<String> imports = paths
                    .filter(path -> path.toString().endsWith(".java"))
                    .flatMap(path -> {
                        try {
                            return Files.readAllLines(path).stream().filter(line -> line.startsWith("import "));
                        } catch (Exception e) {
                            throw new RuntimeException(e);
                        }
                    })
                    .toList();

            assertThat(imports).isNotEmpty(); // 경로를 잘못 짚어 "아무것도 안 읽고 통과" 하는 일을 막는다
            // 127강(095)에는 import com.back.global.app.AppConfig 가 있었다
            assertThat(imports).noneMatch(line -> line.startsWith("import com.back."));
            assertThat(imports).noneMatch(line -> line.startsWith("import org.springframework."));
        }
    }
}
