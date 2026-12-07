package com.back.global.initData;

import com.back.domain.post.post.entity.Post;
import com.back.domain.post.post.service.PostService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.transaction.annotation.Transactional;

/**
 * 앱 시작 시 샘플 데이터를 넣어주는 설정 (dev/test 모두 실행).
 *
 * <p>테스트는 이 샘플 데이터(글 3개, 댓글 5개 ...)를 전제로 작성되어 있다.
 */
@Configuration
@RequiredArgsConstructor
public class BaseInitData {
    // 자기 자신의 "프록시"를 주입받는 트릭.
    // @Transactional 은 프록시를 거쳐 호출될 때만 적용되므로, this.work1() 이 아니라 self.work1() 으로 호출해야 한다.
    // @Lazy 는 "자기 자신을 주입받는" 순환참조를 풀기 위해 필요하다.
    @Autowired
    @Lazy
    private BaseInitData self;
    private final PostService postService;

    // ApplicationRunner: 스프링 컨텍스트가 다 뜬 뒤 1번 실행되는 콜백
    @Bean
    ApplicationRunner baseInitDataApplicationRunner() {
        return args -> {
            self.work1();
        };
    }

    @Transactional
    public void work1() {
        // 이미 데이터가 있으면(파일 DB 로 재시작한 경우 등) 중복 생성하지 않는다.
        if (postService.count() > 0) return;

        Post post1 = postService.write("제목 1", "내용 1");
        Post post2 = postService.write("제목 2", "내용 2");
        Post post3 = postService.write("제목 3", "내용 3");

        post1.addComment("댓글 1-1");
        post1.addComment("댓글 1-2");
        post1.addComment("댓글 1-3");
        post2.addComment("댓글 2-1");
        post2.addComment("댓글 2-2");
    }
}