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
    public RsData<Void> delete(
            @PathVariable int id,
            // 삭제도 수정(27강)과 똑같이: 인증 → 인가 (28강)
            @NotBlank @Size(min = 30, max = 50) @RequestHeader("Authorization") String authorization
    ) {
        // ① 인증 → 401 (세 번째 복붙)
        String apiKey = authorization.replace("Bearer ", "");
        Member actor = memberService.findByApiKey(apiKey)
                .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 apiKey 입니다."));

        Post post = postService.findById(id).get();

        // ② 인가 → 403. 작성자 본인만 삭제할 수 있다. (id 비교 이유는 modify 주석 참고)
        // 강사 코드(028)는 여기 메시지도 "글 수정 권한이 없습니다." 로 복붙돼 있다. 이 저장소는 "삭제" 로 고쳐 쓴다.
        // (강사도 36강에서 "글 삭제 권한이 없습니다." 로 고친다)
        if (actor.getId() != post.getAuthor().getId())
            throw new ServiceException("403-1", "글 삭제 권한이 없습니다.");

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
            // 요청자의 신분증(apiKey)을 HTTP 헤더에서 받는다. (23강)
            // 예) Authorization: Bearer 3f2b8c1e-....
            //
            // 인증정보의 변화: username(9강) → username+password(10강) → apiKey 쿼리스트링(15강)
            //                → Authorization 헤더(23강)
            //
            // 왜 쿼리스트링이 아니라 헤더인가?
            // - URL 은 서버 접근 로그, 브라우저 기록, 프록시 로그에 그대로 남는다. 헤더는 보통 남지 않는다.
            // - 인증정보는 Authorization 헤더에 담는 것이 HTTP 표준 관례. 클라이언트 도구(Postman 의 Authorization 탭 등)도 이걸 전제로 한다.
            //
            // @RequestHeader("Authorization") : 헤더 이름을 직접 지정 (헤더 이름은 대소문자 구분 없음)
            // - required 기본값 true → 헤더가 없으면 MissingRequestHeaderException
            //   → GlobalExceptionHandler 가 400-1 "Authorization-NotBlank-..." RsData 로 바꾼다. (25강)
            // - @NotBlank/@Size 는 15강과 같은 역할. "Bearer " 7자 + UUID 36자 = 43자 → 30~50 범위 안
            //   검증 실패 시 필드 이름은 파라미터 이름(authorization) → "authorization-Size-..."
            @NotBlank @Size(min = 30, max = 50) @RequestHeader("Authorization") String authorization
    ) {
        // "Bearer <apiKey>" 에서 앞의 "Bearer " 를 떼어낸다.
        // Bearer = "소지자". 이 토큰을 가진 사람이 누구든 그 권한을 쓸 수 있다는 뜻 (현금처럼).
        //
        // 주의: replace 는 접두어가 없어도 실패하지 않는다. ("Bearer " 없이 apiKey 만 보내도 통과)
        // 강의 계약을 따르기 위해 그대로 두고, README "자주 헷갈리는 점"에 한계를 적어 둔다.
        String apiKey = authorization.replace("Bearer ", "");

        // 여기부터는 15강과 같다: apiKey 의 주인 = 요청자
        // 스프링부트(서버)는 기억력이 없다(13강). 이 요청이 누구 것인지는 요청 안의 정보로만 알 수 있다.
        // 인증 실패는 ServiceException → GlobalExceptionHandler 가 RsData 양식 + HTTP 401 로 응답 (11강)
        Member actor = memberService.findByApiKey(apiKey)
                .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 apiKey 입니다."));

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
            @RequestBody @Valid PostModifyReqBody reqBody,
            // 글 작성(23강)과 같은 방식으로 요청자를 확인한다. (27강)
            @NotBlank @Size(min = 30, max = 50) @RequestHeader("Authorization") String authorization
    ) {
        // ① 인증(Authentication): 너 누구야? → 실패하면 401
        // (작성 메서드와 똑같은 두 줄이 복붙되고 있다 → 33강에서 Rq 로 모은다)
        String apiKey = authorization.replace("Bearer ", "");
        Member actor = memberService.findByApiKey(apiKey)
                .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 apiKey 입니다."));

        Post post = postService.findById(id).get();

        // ② 인가(Authorization): 너 이거 해도 돼? → 실패하면 403
        // 인증된 회원이라도 "남의 글"은 고칠 수 없다. 작성자 본인만.
        //
        // 왜 객체(actor != post.getAuthor())가 아니라 id 로 비교하나?
        // - author 는 @ManyToOne(fetch = LAZY) → post.getAuthor() 는 실제 Member 가 아니라
        //   Hibernate 프록시(Member 를 상속한 가짜 객체)일 수 있다. == 는 다른 객체라 false 가 될 수 있다.
        // - 프록시도 getId() 는 DB 조회 없이 바로 돌려준다. → id 비교가 안전하고 싸다.
        // - int 끼리라 != 로 비교 (Integer 였다면 equals 를 써야 한다)
        if (actor.getId() != post.getAuthor().getId())
            throw new ServiceException("403-1", "글 수정 권한이 없습니다.");

        postService.modify(post, reqBody.title, reqBody.content);

        return new RsData<>(
                "200-1",
                "%d번 글이 수정되었습니다.".formatted(post.getId())
        );
    }
}