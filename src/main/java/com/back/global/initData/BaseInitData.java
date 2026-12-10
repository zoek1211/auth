package com.back.global.initData;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.domain.post.post.entity.Post;
import com.back.domain.post.post.service.PostService;
import com.back.global.app.AppConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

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
    private final MemberService memberService;
    private final PostService postService;

    // ApplicationRunner: 스프링 컨텍스트가 다 뜬 뒤 1번 실행되는 콜백
    @Bean
    ApplicationRunner baseInitDataApplicationRunner() {
        return args -> {
            self.work1(); // 회원 먼저 (글/댓글의 작성자가 될 사람들)
            self.work2(); // 그다음 글/댓글
        };
    }

    /**
     * 샘플 회원 5명.
     * <ul>
     *   <li>system: 시스템이 자동으로 하는 작업의 주체 (용도는 후속 강의에서)</li>
     *   <li>admin: 관리자</li>
     *   <li>user1~3: 일반 회원 — 테스트에서 주로 user1 을 사용</li>
     * </ul>
     * id 는 생성 순서대로 1~5 가 된다. (user1 = 3번)
     *
     * <p>53강: 샘플 회원의 apiKey 는 username 과 같다. (user1 의 apiKey = "user1")
     * → Postman·curl 에서 로그인해서 UUID 를 복사할 필요 없이 {@code Authorization: Bearer user1} 이면 된다.
     * 가입 API 로 새로 만든 회원은 그대로 UUID.
     *
     * <p>54강: 단, <b>운영(prod)에서는 하지 않는다.</b> 운영 DB 의 admin apiKey 가 "admin" 이면 누구나 관리자로 요청할 수 있다.
     */
    @Transactional
    public void work1() {
        if (memberService.count() > 0) return;

        List<Member> sampleMembers = List.of(
                memberService.join("system", "1234", "시스템"),
                memberService.join("admin", "1234", "관리자"),
                memberService.join("user1", "1234", "유저1"),
                memberService.join("user2", "1234", "유저2"),
                memberService.join("user3", "1234", "유저3")
        );

        // save 를 다시 부르지 않아도 된다: 이 메서드는 @Transactional 이고 join 이 돌려준 엔티티는 "영속 상태"
        // → 트랜잭션이 끝날 때 JPA 가 바뀐 필드를 찾아 UPDATE 한다. (변경 감지, dirty checking)
        // 강사 코드는 회원마다 한 줄씩 쓴다. 5명 모두 같은 규칙이라 반복문으로 썼다.
        // 54강: 추측 가능한 apiKey 는 개발 편의 기능 → 운영이 아닐 때만 (dev, test)
        if (AppConfig.isNotProd())
            sampleMembers.forEach(member -> member.modifyApiKey(member.getUsername()));
    }

    @Transactional
    public void work2() {
        // 이미 데이터가 있으면(파일 DB 로 재시작한 경우 등) 중복 생성하지 않는다.
        if (postService.count() > 0) return;

        // 글/댓글마다 작성자를 섞어서 지정해 둔다.
        // → 조회 응답의 authorId/authorName 이 제대로 "각자의" 작성자를 보여주는지 테스트할 수 있다.
        Member memberUser1 = memberService.findByUsername("user1").get();
        Member memberUser2 = memberService.findByUsername("user2").get();
        Member memberUser3 = memberService.findByUsername("user3").get();

        Post post1 = postService.write(memberUser1, "제목 1", "내용 1");
        Post post2 = postService.write(memberUser1, "제목 2", "내용 2");
        Post post3 = postService.write(memberUser2, "제목 3", "내용 3");

        post1.addComment(memberUser1, "댓글 1-1");
        post1.addComment(memberUser1, "댓글 1-2");
        post1.addComment(memberUser2, "댓글 1-3");
        post2.addComment(memberUser3, "댓글 2-1");
        post2.addComment(memberUser3, "댓글 2-2");
    }
}