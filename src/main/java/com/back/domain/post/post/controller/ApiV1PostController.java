package com.back.domain.post.post.controller;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.domain.post.post.dto.PostDto;
import com.back.domain.post.post.entity.Post;
import com.back.domain.post.post.service.PostService;
import com.back.global.exception.ServiceException;
import com.back.global.rsData.RsData;
import io.swagger.v3.oas.annotations.Operation;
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
@Validated
@RequestMapping("/api/v1/posts")
@RequiredArgsConstructor
@Tag(name = "ApiV1PostController", description = "API 글 컨트롤러")
public class ApiV1PostController {
    private final PostService postService;
    private final MemberService memberService;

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
        Post post = postService.findById(id).get();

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
            @RequestBody @Valid PostWriteReqBody reqBody,
            // 요청자가 "나는 username 이 ○○인 사람입니다" 라고 밝히는 값 (9강)
            // - 애너테이션 없는 단순 타입 파라미터는 @RequestParam(required = false) 처럼 동작 → 없으면 null
            // - 그래서 @NotBlank 로 직접 검증한다. 이 검증은 클래스의 @Validated 덕분에 동작하고,
            //   실패하면 ConstraintViolationException → GlobalExceptionHandler 에서 400 으로 응답
            @NotBlank @Size(min = 2, max = 30) String username,
            // username 은 누구나 알 수 있지만 password 는 본인만 안다 → 사칭 방지 (10강)
            // 예) POST /api/v1/posts?username=user1&password=1234
            @NotBlank @Size(min = 2, max = 30) String password
    ) {
        // 스프링부트(서버)는 기억력이 없다(13강). 이 요청이 누구 것인지는 요청 안의 정보로만 알 수 있다.
        //
        // 인증 실패는 모두 ServiceException 으로 던진다. (11강)
        // → GlobalExceptionHandler 가 같은 RsData 양식 + HTTP 401 로 응답 (오류 양식 통일)
        // 401 Unauthorized = "당신이 누구인지 확인하지 못했다" (인증 실패)
        Member actor = memberService.findByUsername(username)
                .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 회원입니다."));

        if (!actor.getPassword().equals(password))
            throw new ServiceException("401-2", "비밀번호가 일치하지 않습니다.");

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
        Post post = postService.findById(id).get();

        postService.modify(post, reqBody.title, reqBody.content);

        return new RsData<>(
                "200-1",
                "%d번 글이 수정되었습니다.".formatted(post.getId())
        );
    }
}