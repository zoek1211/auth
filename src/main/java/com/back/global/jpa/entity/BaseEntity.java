package com.back.global.jpa.entity;

import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.Objects;

import static jakarta.persistence.GenerationType.IDENTITY;
import static lombok.AccessLevel.PROTECTED;

/**
 * 모든 엔티티(Post, PostComment, 이후 Member)의 공통 부모.
 *
 * <ul>
 *   <li>{@code @MappedSuperclass}: 이 클래스 자체는 테이블이 아니고, 필드만 자식 테이블에 컬럼으로 들어간다.</li>
 *   <li>{@code @EntityListeners(AuditingEntityListener.class)} + {@code @CreatedDate/@LastModifiedDate}:
 *       저장/수정 시각을 자동으로 채운다. ({@code @EnableJpaAuditing} 은 BackApplication 에 있음)</li>
 *   <li>equals/hashCode 를 id 기준으로 재정의: 같은 id 면 같은 엔티티로 본다.
 *       (이후 "글 작성자 == 요청자" 같은 비교에 쓰인다)</li>
 *   <li>id 세터는 {@code protected} (84강): 보통 id 는 DB 가 정한다. 예외는 "액세스 토큰으로 만든 회원" 하나라서
 *       자식 엔티티({@code Member})만 쓸 수 있게 열어 둔다.</li>
 * </ul>
 */
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
@Getter
public abstract class BaseEntity {
    @Id
    @GeneratedValue(strategy = IDENTITY)
    // 84강: 처음엔 필드를 protected 로 열었다가(084), 필드는 private 그대로 두고 세터만 protected 로(084-2).
    // 필드를 열면 자식이 아무 데서나 id 를 바꿀 수 있지만, 세터는 "id 를 세팅하는 곳" 을 검색할 수 있다.
    @Setter(PROTECTED)
    private int id;

    @CreatedDate
    private LocalDateTime createDate;

    @LastModifiedDate
    private LocalDateTime modifyDate;

    @Override
    public boolean equals(Object o) {
        if (o == this) return true;
        if (o == null || getClass() != o.getClass()) return false;
        BaseEntity that = (BaseEntity) o;
        return id == that.id;
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}