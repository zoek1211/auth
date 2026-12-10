package com.back.global.app;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * AppConfig 의 환경 확인 메서드. (54강, 강의에는 없는 테스트)
 *
 * <p>static 메서드인데도 {@code @SpringBootTest} 가 필요하다: 스프링이 AppConfig 빈을 만들면서
 * 세터로 static 필드({@code environment})를 채워야 값이 생긴다.
 *
 * <p>prod 프로필 테스트는 일부러 두지 않았다. 다른 프로필로 컨텍스트를 하나 더 띄우면 그 컨텍스트가 static 필드를
 * <b>덮어써서</b>, 이후 test 컨텍스트를 재사용하는 테스트들도 prod 로 보이게 된다. (static 주입의 함정 → README 042)
 * prod 동작은 bootRun 으로 확인했다.
 */
@ActiveProfiles("test")
@SpringBootTest
public class AppConfigTest {
    @Test
    @DisplayName("test 프로필: isTest·isNotProd 는 true, isDev·isProd 는 false")
    void t1() {
        assertThat(AppConfig.isTest()).isTrue(); // 강사 코드(!matchesProfiles("test"))라면 여기서 실패한다
        assertThat(AppConfig.isNotProd()).isTrue();
        assertThat(AppConfig.isDev()).isFalse();
        assertThat(AppConfig.isProd()).isFalse();
    }
}
