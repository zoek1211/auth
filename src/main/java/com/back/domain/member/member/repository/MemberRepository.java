package com.back.domain.member.member.repository;

import com.back.domain.member.member.entity.Member;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * 회원 리포지터리.
 * Spring Data JPA 가 메서드 이름을 해석해서 쿼리를 만들어 준다.
 */
public interface MemberRepository extends JpaRepository<Member, Integer> {
    // SELECT * FROM member WHERE username = ?
    // 없을 수도 있으므로 null 대신 Optional 로 받는다.
    Optional<Member> findByUsername(String username);

    // SELECT * FROM member WHERE api_key = ?
    // apiKey 에 unique 가 걸려 있으므로 결과는 최대 1명 (unique 제약은 인덱스도 만들어서 조회도 빠르다)
    Optional<Member> findByApiKey(String apiKey);
}
