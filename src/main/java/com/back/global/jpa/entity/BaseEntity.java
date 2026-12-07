package com.back.global.jpa.entity;

import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.Objects;

import static jakarta.persistence.GenerationType.IDENTITY;

/**
 * 모든 엔티티(Post, PostComment, 이후 Member)의 공통 부모.
 *
 * <ul>
 *   <li>{@code @MappedSuperclass}: 이 클래스 자체는 테이블이 아니고, 필드만 자식 테이블에 컬럼으로 들어간다.</li>
 *   <li>{@code @EntityListeners(AuditingEntityListener.class)} + {@code @CreatedDate/@LastModifiedDate}:
 *       저장/수정 시각을 자동으로 채운다. ({@code @EnableJpaAuditing} 은 BackApplication 에 있음)</li>
 *   <li>equals/hashCode 를 id 기준으로 재정의: 같은 id 면 같은 엔티티로 본다.
 *       (이후 "글 작성자 == 요청자" 같은 비교에 쓰인다)</li>
 * </ul>
 */
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
@Getter
public abstract class BaseEntity {
    @Id
    @GeneratedValue(strategy = IDENTITY)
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