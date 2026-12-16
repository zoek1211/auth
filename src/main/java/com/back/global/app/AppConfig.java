package com.back.global.app;

import com.back.standard.util.Ut;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.ObjectMapper;

/**
 * 앱 전역 설정 · 실행 환경(프로필) 확인. (54강)
 *
 * <p>어디서든 주입 없이 {@code if (AppConfig.isNotProd())} 처럼 쓰려고 <b>static 메서드</b>로 둔다.
 * <ul>
 *   <li>편의성: 환경을 확인하려는 클래스마다 {@link Environment} 를 주입받지 않아도 된다.</li>
 *   <li>가독성: {@code AppConfig.isDev()} 가 {@code environment.matchesProfiles("dev")} 보다 읽기 쉽다.</li>
 * </ul>
 *
 * <h3>static 필드에 의존성 주입 받기 (54강)</h3>
 * 스프링은 <b>객체(빈)</b>에 주입한다. static 필드는 객체가 아니라 클래스에 붙어 있어서 {@code @Autowired} 를 붙여도 무시된다.
 * 롬복 {@code @RequiredArgsConstructor} 도 static 필드는 생성자에 넣지 않는다. 그래서 직접 쓴다.
 * <ol>
 *   <li>static 필드를 선언하고</li>
 *   <li><b>static 이 아닌</b> 세터에 {@code @Autowired} 를 붙이면</li>
 *   <li>스프링이 AppConfig 빈을 만들 때 세터를 호출 → 세터가 static 필드에 저장</li>
 * </ol>
 * 생성자 주입({@code public AppConfig(Environment e) { AppConfig.environment = e; }})으로도 된다. (강사 {@code 054})
 * 이 저장소는 강사의 최종형({@code 054-2})인 세터 주입을 쓴다. "빈을 만들면서 static 에 옮겨 담는다"는 의도가 이름에 드러난다.
 *
 * <p><b>주의</b>: 스프링 컨텍스트가 뜨기 전(빈 생성 전)에 부르면 {@code environment} 가 null 이다.
 * {@code BaseInitData} 처럼 앱이 다 뜬 뒤 실행되는 코드에서 쓴다.
 */
@Configuration
public class AppConfig {
    private static Environment environment;

    /**
     * 스프링이 AppConfig 빈을 만들 때 호출한다. static 이면 스프링이 호출하지 않으므로 인스턴스 메서드여야 한다.
     */
    @Autowired
    public void setEnvironment(Environment environment) {
        AppConfig.environment = environment;
    }

    // 127강: 스프링 부트가 만든 ObjectMapper 를 static 에 담아 두고 Ut.json 이 꺼내 쓴다. environment 와 같은 "static 에 주입" 방식
    private static ObjectMapper objectMapper;

    /**
     * 스프링 부트가 만든(= {@code spring.jackson.*} 설정이 적용된) {@link ObjectMapper} 를 static 필드에 담는다. (127강)
     */
    @Autowired
    public void setObjectMapper(ObjectMapper objectMapper) {
        AppConfig.objectMapper = objectMapper;
    }

    /** 스프링 부트의 ObjectMapper (127강). 스프링이 뜨기 전에는 null */
    public static ObjectMapper getObjectMapper() {
        return objectMapper;
    }

    /**
     * {@code Ut.json} 에 스프링 부트의 ObjectMapper 를 넣어 준다. (127-2)
     *
     * <p>127강에는 Ut 가 {@code AppConfig.getObjectMapper()} 를 불렀다 = standard 가 global 을 알았다.
     * 방향을 뒤집어, 앱을 아는 쪽(AppConfig)이 앱을 모르는 쪽(Ut)에 넣어 준다. 의존 방향: global → standard (반대는 없음)
     *
     * <p>{@code @PostConstruct}: 이 빈의 주입(위의 {@code @Autowired} 세터들)이 <b>모두 끝난 뒤</b> 스프링이 한 번 불러 준다.
     * 생성자 안에서는 아직 세터 주입 전이라 objectMapper 가 null 이다.
     */
    @PostConstruct
    public void postConstruct() {
        Ut.json.objectMapper = objectMapper;
    }

    /** dev 프로필(로컬 개발, {@code ./gradlew bootRun})인가 */
    public static boolean isDev() {
        return environment.matchesProfiles("dev");
    }

    /**
     * test 프로필({@code @ActiveProfiles("test")})인가.
     * 강사 코드는 {@code !environment.matchesProfiles("test")} 로 이름과 반대다. 이 저장소는 바르게 구현하고 AppConfigTest 로 고정했다.
     */
    public static boolean isTest() {
        return environment.matchesProfiles("test");
    }

    /** prod 프로필(운영 서버)인가 */
    public static boolean isProd() {
        return environment.matchesProfiles("prod");
    }

    /** 운영이 아닌가 (dev, test, 프로필 없음). 개발 편의 기능을 켤지 정할 때 쓴다. */
    public static boolean isNotProd() {
        return !isProd();
    }

    /**
     * 비밀번호 암호화기. (104강, 108-2강에서 SecurityConfig 에서 이리로 이사)
     *
     * <p>BCrypt = <b>단방향</b> 해시. 해시값에서 원래 비밀번호를 되돌릴(복호화) 방법이 없다.
     * 로그인 때는 입력값을 같은 방식으로 해시해서 비교한다({@code matches}).
     * 같은 "1234" 라도 매번 다른 솔트(랜덤 값)가 섞여 해시가 달라진다 → 해시 표(레인보우 테이블)로 역추적하기 어렵다.
     *
     * <p>왜 SecurityConfig 가 아닌가(108-2강): {@code @Bean} 메서드는 그 설정 클래스 빈이 먼저 만들어져야 호출된다.
     * SecurityConfig 는 생성자로 CustomAuthenticationFilter 를 받고, 필터 → Rq → MemberService → PasswordEncoder 라서
     * "필터를 만들려면 SecurityConfig 가, SecurityConfig 를 만들려면 필터가" 필요한 순환이 생긴다.
     * 아무것도 주입받지 않는 AppConfig 로 옮기면 고리가 끊긴다.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
