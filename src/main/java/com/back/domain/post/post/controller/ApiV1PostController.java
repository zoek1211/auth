package com.back.domain.post.post.controller;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.domain.post.post.dto.PostDto;
import com.back.domain.post.post.entity.Post;
import com.back.domain.post.post.service.PostService;
import com.back.global.rq.Rq;
import com.back.global.rsData.RsData;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
// 메서드 파라미터에 직접 붙인 검증 애너테이션(@NotBlank 등)을 동작시키기 위해 필요하다.
// (@RequestBody 객체 안의 필드 검증은 @Valid 만으로 동작 → MethodArgumentNotValidException
//  파라미터 자체 검증은 @Validated + AOP 로 동작 → ConstraintViolationException)
// 33강에서 헤더 파라미터가 사라져 지금은 검증할 파라미터가 없지만, 강사 코드처럼 남겨 둔다.
@Validated
@RequestMapping("/api/v1/posts")
@RequiredArgsConstructor
@Tag(name = "ApiV1PostController", description = "API 글 컨트롤러")
// 57강: SpringDocConfig 의 bearerAuth 방식을 이 컨트롤러의 모든 API 에 적용 → Swagger UI 의 Authorize 값이 헤더로 나간다
@SecurityRequirement(name = "bearerAuth")
public class ApiV1PostController {
    private final PostService postService;
    private final MemberService memberService; // 85강: 작성자 이름을 DB 에서 (임시)
    // 요청 스코프 빈이지만 싱글톤 컨트롤러에 주입할 수 있다 → 실제로는 프록시가 들어온다. (31~32강)
    // MemberService 는 더 이상 필요 없다: 회원 찾기는 Rq 가 한다. (33강)
    private final Rq rq;

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "다건 조회")
    public List<PostDto> getItems() {
        List<Post> items = postService.findAll();

        return items
                .stream()
                .map(PostDto::new)
                .toList();
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    @Operation(summary = "단건 조회")
    public PostDto getItem(
            @PathVariable int id
    ) {
        Post post = postService.findById(id).get();

        return new PostDto(post);
    }

    @DeleteMapping("/{id}")
    @Transactional
    @Operation(summary = "삭제")
    public RsData<Void> delete(@PathVariable int id) {
        // ① 인증 → 401 (28강에서 붙이고, 33강에서 Rq 로 모음)
        Member actor = rq.getActor();

        Post post = postService.findById(id).get();

        // ② 인가 → 403-2. 판단은 글(엔티티)이 한다. (36강, 그 전에는 여기서 id 를 직접 비교)
        post.checkActorCanDelete(actor);

        postService.delete(post);

        return new RsData<>(
                "200-1",
                "%d번 글이 삭제되었습니다.".formatted(id)
        );
    }


    public record PostWriteReqBody(
            @NotBlank
            @Size(min = 2, max = 100)
            String title,
            @NotBlank
            @Size(min = 2, max = 5000)
            String content
    ) {
    }

    @PostMapping
    @Transactional
    @Operation(summary = "작성")
    public RsData<PostDto> write(
            @RequestBody @Valid PostWriteReqBody reqBody
    ) {
        // 요청자(actor) = Authorization: Bearer <apiKey> 의 주인
        //
        // 인증정보의 변화: username(9강) → username+password(10강) → apiKey 쿼리스트링(15강)
        //                → Authorization 헤더(23강) → Rq.getActor() 로 모음(33강)
        //
        // 23강~30강에는 @RequestHeader 파라미터 + replace + findByApiKey 세 줄이 6곳에 복붙돼 있었다.
        // 이제 헤더 해석·회원 조회·401 처리는 전부 Rq 안에 있다.
        // → 인증 방식이 바뀌어도(쿠키, JWT ...) Rq 한 곳만 고치면 된다.
        //
        // 85강: 84강부터 토큰으로 인증하면 rq.getActor() 는 id·username 만 있는 "사본" 이다.
        // 응답의 작성자 이름(authorName)을 채우려고 id 로 DB 의 진짜 회원을 다시 찾는다. (임시 — 86강에서 토큰에 name 을 넣어 제거)
        Member actor = memberService.findById(rq.getActor().getId()).get();

        Post post = postService.write(actor, reqBody.title, reqBody.content);

        return new RsData<>(
                "201-1",
                "%d번 글이 작성되었습니다.".formatted(post.getId()),
                new PostDto(post)
        );
    }


    public record PostModifyReqBody(
            @NotBlank
            @Size(min = 2, max = 100)
            String title,
            @NotBlank
            @Size(min = 2, max = 5000)
            String content
    ) {
    }

    @PutMapping("/{id}")
    @Transactional
    @Operation(summary = "수정")
    public RsData<Void> modify(
            @PathVariable int id,
            @RequestBody @Valid PostModifyReqBody reqBody
    ) {
        // ① 인증(Authentication): 너 누구야? → 실패하면 401 (27강, 33강에서 Rq 로 모음)
        Member actor = rq.getActor();

        Post post = postService.findById(id).get();

        // ② 인가(Authorization): 너 이거 해도 돼? → 실패하면 403-1
        // 인증된 회원이라도 "남의 글"은 고칠 수 없다. 작성자 본인만.
        // 27~33강에는 여기서 actor.getId() != post.getAuthor().getId() 를 직접 비교했다.
        // 36강: "누가 이 글을 고칠 수 있나"는 글의 규칙 → 엔티티 메서드로. (id 로 비교하는 이유도 그쪽 주석에)
        post.checkActorCanModify(actor);

        postService.modify(post, reqBody.title, reqBody.content);

        return new RsData<>(
                "200-1",
                "%d번 글이 수정되었습니다.".formatted(post.getId())
        );
    }
}