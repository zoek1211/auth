package com.back.global.web;

import io.swagger.v3.oas.annotations.Operation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 128강 「주기적으로 액션 메서드에 @Transactional, @Operation 체크 작업 필수」 를 사람 대신 테스트가 한다. (강의에 없는 테스트)
 *
 * <p>규칙 (강의 노트)
 * <ul>
 *   <li>{@code @Operation} — 무조건 단다 (Swagger 문서의 요약)</li>
 *   <li>{@code @Transactional} — DB 쓰기·수정·삭제가 하나라도 있으면 그냥, 조회만이면 {@code readOnly = true}, DB 를 안 쓰면 없음</li>
 * </ul>
 * "DB 를 쓰는가" 는 메서드 본문을 읽어야 알 수 있어 자동으로 확인할 수 없다. 기계적으로 확인할 수 있는 것만 검사한다:
 * {@code @Operation} 이 있는가, GET(조회) 액션에 {@code @Transactional} 이 있다면 {@code readOnly} 인가.
 *
 * <p>액션 목록은 스프링 MVC 가 실제로 등록한 매핑({@link RequestMappingHandlerMapping})에서 가져온다.
 * 컨트롤러를 새로 만들어도 이 테스트를 고칠 필요가 없다.
 */
@ActiveProfiles("test")
@SpringBootTest
public class ActionAnnotationRuleTest {
    // 스프링 부트에는 같은 타입의 매핑 빈이 여럿(예: 액추에이터용) 있을 수 있어 이름으로 고른다
    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    /** 우리 코드(com.back)의 액션만. springdoc 등 라이브러리가 등록한 엔드포인트는 뺀다 */
    private List<Map.Entry<RequestMappingInfo, HandlerMethod>> ourActions() {
        List<Map.Entry<RequestMappingInfo, HandlerMethod>> actions = handlerMapping.getHandlerMethods()
                .entrySet()
                .stream()
                .filter(entry -> entry.getValue().getBeanType().getPackageName().startsWith("com.back"))
                .toList();

        assertThat(actions).isNotEmpty(); // 아무것도 못 찾고 "통과" 하는 일을 막는다
        return actions;
    }

    /** 사람이 읽기 좋은 이름: ApiV1PostController#write */
    private String nameOf(HandlerMethod handlerMethod) {
        return handlerMethod.getBeanType().getSimpleName() + "#" + handlerMethod.getMethod().getName();
    }

    @Test
    @DisplayName("모든 액션에 @Operation 이 있다 (128강)")
    void t1() {
        List<String> missing = ourActions().stream()
                .map(Map.Entry::getValue)
                .filter(handlerMethod -> !handlerMethod.hasMethodAnnotation(Operation.class))
                .map(this::nameOf)
                .toList();

        assertThat(missing).as("@Operation 이 없는 액션").isEmpty();
    }

    @Test
    @DisplayName("GET(조회) 액션에 @Transactional 이 있다면 readOnly = true (128강)")
    void t2() {
        List<String> notReadOnly = ourActions().stream()
                .filter(entry -> entry.getKey().getMethodsCondition().getMethods().equals(java.util.Set.of(RequestMethod.GET)))
                .map(Map.Entry::getValue)
                .filter(handlerMethod -> {
                    // 메서드에 붙은 @Transactional (클래스에 붙은 것은 이 프로젝트에서 쓰지 않는다)
                    Transactional transactional = AnnotatedElementUtils.findMergedAnnotation(handlerMethod.getMethod(), Transactional.class);
                    return transactional != null && !transactional.readOnly();
                })
                .map(this::nameOf)
                .toList();

        assertThat(notReadOnly).as("readOnly 가 아닌 조회 액션").isEmpty();
    }
}
