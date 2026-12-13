
package com.example.service_a;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.Principal;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.http.MediaType;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class MemoController {

    private static final List<Memo> memos =
            new CopyOnWriteArrayList<>();

    private static final AtomicLong idGenerator = new AtomicLong(1);

    // ECC 키 쌍 생성
    private static final KeyPair keyPair = generateKeyPair();

    private static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator generator =
                    KeyPairGenerator.getInstance("EC");

            generator.initialize(
                    new ECGenParameterSpec("secp256r1"));

            return generator.generateKeyPair();

        } catch (Exception e) {
            throw new RuntimeException("ECC 키 생성 실패", e);
        }
    }

    // 사용자 이름 가져오기
    private String getUsername(Principal principal) {
        if (principal instanceof OAuth2AuthenticationToken token) {
            String username =
                    token.getPrincipal().getAttribute("preferred_username");

            if (username != null && !username.isBlank()) {
                return username;
            }
        }

        return principal.getName();
    }

    // 제목과 내용을 서명 데이터로 변환
    private byte[] getData(String title, String content) {
        String data = title.length() + ":" + title
                    + content.length() + ":" + content;

        return data.getBytes(StandardCharsets.UTF_8);
    }

    // ECDSA 전자서명 생성
    private String createSignature(String title, String content) {
        try {
            Signature signature =
                    Signature.getInstance("SHA256withECDSA");

            signature.initSign(keyPair.getPrivate());
            signature.update(getData(title, content));

            byte[] signedData = signature.sign();

            return Base64.getEncoder().encodeToString(signedData);

        } catch (Exception e) {
            throw new RuntimeException("전자서명 생성 실패", e);
        }
    }

    // 공개키를 이용한 전자서명 검증
    private boolean verifySignature(Memo memo) {
        try {
            Signature signature =
                    Signature.getInstance("SHA256withECDSA");

            signature.initVerify(keyPair.getPublic());
            signature.update(getData(
                    memo.getTitle(), memo.getContent()));

            byte[] signedData =
                    Base64.getDecoder().decode(memo.getSignature());

            return signature.verify(signedData);

        } catch (Exception e) {
            return false;
        }
    }

    // 메모 목록
    @GetMapping("/")
    public String home(Model model, Principal principal) {

        for (Memo memo : memos) {
            memo.setSignatureValid(verifySignature(memo));
        }

        model.addAttribute("memos", memos);
        model.addAttribute("username", getUsername(principal));

        return "memo";
    }

    // 메모 작성 및 서명 생성
    @PostMapping("/memo/write")
    public String write(
            @RequestParam String title,
            @RequestParam String content,
            Principal principal) {

        String signedData = createSignature(title, content);

        Memo memo = new Memo(
                idGenerator.getAndIncrement(),
                title,
                content,
                getUsername(principal),
                signedData
        );

        memos.add(memo);

        return "redirect:/";
    }

    // 메모 수정 및 재서명
    @PostMapping("/memo/edit/{id}")
    public String edit(
            @PathVariable Long id,
            @RequestParam String title,
            @RequestParam String content) {

        for (Memo memo : memos) {
            if (memo.getId().equals(id)) {
                memo.setTitle(title);
                memo.setContent(content);

                memo.setSignature(
                        createSignature(title, content));

                memo.setSignatureValid(true);
                break;
            }
        }

        return "redirect:/";
    }

    // 메모 삭제
    @PostMapping("/memo/delete/{id}")
    public String delete(@PathVariable Long id) {
        memos.removeIf(memo -> memo.getId().equals(id));

        return "redirect:/";
    }

    // ECDSA 변조 테스트
    @GetMapping(
        value = "/memo/tamper-test/{id}",
        produces = MediaType.TEXT_PLAIN_VALUE
    )
    @ResponseBody
    public String tamperTest(@PathVariable Long id) {

        for (Memo memo : memos) {
            if (memo.getId().equals(id)) {

                // 원본 내용과 서명 저장
                String originalContent = memo.getContent();
                String originalSignature = memo.getSignature();

                // 원본 서명 검증
                boolean originalResult = verifySignature(memo);

                // 내용만 임의로 변경
                memo.setContent(originalContent + " [변조됨]");

                // 기존 서명으로 검증
                boolean tamperedResult = verifySignature(memo);

                // 원래 데이터로 복구
                memo.setContent(originalContent);
                memo.setSignature(originalSignature);

                return "===== ECDSA 변조 테스트 =====\n\n"
                     + "메모 ID: " + id + "\n"
                     + "원본 검증 결과: " + originalResult + "\n"
                     + "변조 후 검증 결과: " + tamperedResult + "\n\n"
                     + (originalResult && !tamperedResult
                        ? "테스트 성공: 메모 변조를 탐지했습니다."
                        : "테스트 실패: 검증 결과를 확인하세요.");
            }
        }

        return "해당 ID의 메모를 찾을 수 없습니다.";
    }

    // 메모 클래스
    public static class Memo {

        private Long id;
        private String title;
        private String content;
        private String author;
        private String signature;
        private boolean signatureValid;

        public Memo(Long id, String title, String content,
                    String author, String signature) {
            this.id = id;
            this.title = title;
            this.content = content;
            this.author = author;
            this.signature = signature;
            this.signatureValid = true;
        }

        public Long getId() { return id; }
        public String getTitle() { return title; }
        public String getContent() { return content; }
        public String getAuthor() { return author; }
        public String getSignature() { return signature; }
        public boolean isSignatureValid() { return signatureValid; }

        public void setTitle(String title) {
            this.title = title;
        }

        public void setContent(String content) {
            this.content = content;
        }

        public void setSignature(String signature) {
            this.signature = signature;
        }

        public void setSignatureValid(boolean signatureValid) {
            this.signatureValid = signatureValid;
        }
    }
}
