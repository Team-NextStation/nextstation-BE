package com.cotato.nextstation.domain.image.service.command;

import com.cotato.nextstation.domain.image.dto.response.PresignedUrlResponse;
import com.cotato.nextstation.domain.image.enums.S3Folder;
import com.cotato.nextstation.domain.image.exception.ImageErrorCode;
import com.cotato.nextstation.domain.journal.entity.Journal;
import com.cotato.nextstation.domain.member.service.query.AdminGuard;
import com.cotato.nextstation.domain.place.repository.PlaceImageRepository;
import com.cotato.nextstation.domain.journal.repository.JournalRepository;
import com.cotato.nextstation.domain.post.repository.PostRepository;
import com.cotato.nextstation.global.exception.CustomException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectsResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.ObjectIdentifier;
import software.amazon.awssdk.services.s3.model.S3Error;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
public class ImageCommandService {

    private static final Duration PRESIGNED_URL_EXPIRATION = Duration.ofMinutes(10);
    private static final String ALLOWED_DELETE_PREFIX = "images/uploads/";
    private static final String STATIC_PLACE_DELETE_PREFIX = S3Folder.STATIC_PLACE.getPath() + "/";
    private static final String STATIC_EVENT_DELETE_PREFIX = S3Folder.EVENT.getPath() + "/";
    private static final List<S3Folder> MEMBER_OWNED_FOLDERS = List.of(S3Folder.PROFILE, S3Folder.JOURNAL);
    private static final Set<S3Folder> ADMIN_ONLY_FOLDERS = Set.of(S3Folder.STATIC_PLACE, S3Folder.EVENT);

    private final JournalRepository journalRepository;
    private final PlaceImageRepository placeImageRepository;
    private final PostRepository postRepository;
    private final AdminGuard adminGuard;
    private final S3Presigner s3Presigner;
    private final S3Client s3Client;
    private final String bucketName;
    private final String region;

    public ImageCommandService(S3Presigner s3Presigner,
                               S3Client s3Client,
                               JournalRepository journalRepository,
                               PlaceImageRepository placeImageRepository,
                               PostRepository postRepository,
                               AdminGuard adminGuard,
                               @Value("${aws.s3.bucket-name}") String bucketName,
                                @Value("${spring.cloud.aws.region.static}") String region) {
        this.s3Presigner = s3Presigner;
        this.s3Client = s3Client;
        this.journalRepository = journalRepository;
        this.placeImageRepository = placeImageRepository;
        this.postRepository = postRepository;
        this.adminGuard = adminGuard;
        this.bucketName = bucketName;
        this.region = region;
    }

    // Presigned URL 생성
    public PresignedUrlResponse getPresignedUrl(S3Folder folder, Long memberId, Long journalId,
                                               String kakaoPlaceId, String fileName) {
        validateAdminUploadPermission(folder, memberId);
        validateJournalOwnership(folder, memberId, journalId);

        String extension = getExtension(fileName);
        String contentType = mapContentType(extension);
        String key = createS3Key(folder, memberId, journalId, kakaoPlaceId, extension);

        // 전체 URL 생성
        String imageUrl = "https://%s.s3.%s.amazonaws.com/%s".formatted(bucketName, region, key);

        // S3에 업로드할 요청 정보 설정
        PutObjectRequest objectRequest = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .contentType(contentType)
                .build();

        // Presigned 요청 설정 (유효기간 10분)
        PutObjectPresignRequest presignRequest = PutObjectPresignRequest.builder()
                .signatureDuration(PRESIGNED_URL_EXPIRATION)
                .putObjectRequest(objectRequest)
                .build();

        PresignedPutObjectRequest presignedRequest = s3Presigner.presignPutObject(presignRequest);

        return new PresignedUrlResponse(presignedRequest.url().toString(), imageUrl, contentType);
    }

    // 다중 Presigned URL 생성
    public List<PresignedUrlResponse> getPresignedUrls(
            S3Folder folder, Long memberId, Long journalId, String kakaoPlaceId, List<String> fileNames) {
        if (folder != S3Folder.JOURNAL && folder != S3Folder.STATIC_PLACE) {
            throw new CustomException(ImageErrorCode.PROFILE_NOT_ALLOWED_IN_BATCH);
        }

        // journalId null이면 각 단일 발급에서 journalId 없는 경로로 처리됨

        return fileNames.stream()
                .map(fileName -> getPresignedUrl(folder, memberId, journalId, kakaoPlaceId, fileName))
                .toList();
    }

    // 이미지 삭제
    public void deleteImage(String imageUrl, Long memberId) {
        String key = extractKeyFromImageUrl(imageUrl);

        if (key.startsWith(STATIC_PLACE_DELETE_PREFIX)) {
            validatePlaceImageDeletable(imageUrl, memberId);
        } else if (key.startsWith(STATIC_EVENT_DELETE_PREFIX)) {
            validateEventImageDeletable(imageUrl, memberId);
        } else if (key.startsWith(ALLOWED_DELETE_PREFIX)) {
            validateOwnership(key, memberId);
        } else {
            log.warn("삭제 불가 경로 요청: key={}", key);
            throw new CustomException(ImageErrorCode.UNSUPPORTED_UPLOAD_FOLDER);
        }

        DeleteObjectRequest deleteRequest = DeleteObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .build();
        s3Client.deleteObject(deleteRequest);
        log.info("S3 이미지 삭제 완료: key={}", key);
    }

    /**
     * 파기 대상 회원이 올린 이미지(프로필/일지)를 prefix 단위로 모두 삭제한다.
     * <p>
     * DB의 이미지 URL이 아닌 prefix를 기준으로 하므로 업로드 후 저장되지 않았거나 DB에서만 빠진 파일까지 함께 정리된다.
     *
     * @return 모두 삭제했으면 true, 목록 조회나 삭제가 하나라도 실패하면 false
     */
    public boolean deleteAllOfMember(Long memberId) {
        try {
            int deleted = 0;
            for (S3Folder folder : MEMBER_OWNED_FOLDERS) {
                deleted += deleteAllUnder("%s/%d/".formatted(folder.getPath(), memberId));
            }
            log.info("탈퇴 회원 S3 이미지 삭제 완료: memberId={}, deleted={}", memberId, deleted);
            return true;
        } catch (Exception e) {
            log.warn("탈퇴 회원 S3 이미지 삭제 실패: memberId={}", memberId, e);
            return false;
        }
    }

    // ListObjectsV2 한 페이지 최대 크기(1000)가 DeleteObjects 한 번의 최대 개수와 같아 페이지 단위로 그대로 삭제한다
    private int deleteAllUnder(String prefix) {
        int deleted = 0;
        for (ListObjectsV2Response page : s3Client.listObjectsV2Paginator(r -> r.bucket(bucketName).prefix(prefix))) {
            List<ObjectIdentifier> objects = page.contents().stream()
                    .map(object -> ObjectIdentifier.builder().key(object.key()).build())
                    .toList();
            if (objects.isEmpty()) {
                continue;
            }

            DeleteObjectsResponse response = s3Client.deleteObjects(r -> r.bucket(bucketName)
                    .delete(d -> d.objects(objects).quiet(true)));

            // DeleteObjects는 일부 객체가 실패해도 200을 반환하므로 errors를 직접 확인한다
            if (response.hasErrors() && !response.errors().isEmpty()) {
                S3Error first = response.errors().get(0);
                throw new IllegalStateException("S3 일부 객체 삭제 실패: prefix=%s, failed=%d, firstKey=%s, code=%s"
                        .formatted(prefix, response.errors().size(), first.key(), first.code()));
            }
            deleted += objects.size();
        }
        return deleted;
    }

    /**
     * 장소 사진은 회원 소유 경로가 아니므로 소유권 대신 관리자 권한으로 판정한다.
     * <p>
     * 참조가 없는 경우는 업로드 후 저장하지 않고 취소한 사진이므로 바로 삭제한다.
     */
    private void validatePlaceImageDeletable(String imageUrl, Long memberId) {
        requireMemberId(memberId);
        adminGuard.requireAdmin(memberId);

        if (placeImageRepository.existsByImageUrl(imageUrl)) {
            log.warn("장소가 참조 중인 사진 삭제 시도: imageUrl={}, memberId={}", imageUrl, memberId);
            throw new CustomException(ImageErrorCode.PLACE_IMAGE_IN_USE);
        }
        log.info("참조 없는 장소 사진 삭제 진행: imageUrl={}, memberId={}", imageUrl, memberId);
    }

    /**
     * 이벤트 사진은 회원 소유 경로가 아니므로 소유권 대신 관리자 권한으로 판정한다.
     * <p>
     * 참조가 없는 경우는 업로드 후 저장하지 않고 취소했거나, 이미지 교체로 이전 이미지가 된 경우라 바로 삭제한다.
     */
    private void validateEventImageDeletable(String imageUrl, Long memberId) {
        requireMemberId(memberId);
        adminGuard.requireAdmin(memberId);

        if (postRepository.existsByImageUrl(imageUrl)) {
            log.warn("이벤트가 참조 중인 사진 삭제 시도: imageUrl={}, memberId={}", imageUrl, memberId);
            throw new CustomException(ImageErrorCode.EVENT_IMAGE_IN_USE);
        }
        log.info("참조 없는 이벤트 사진 삭제 진행: imageUrl={}, memberId={}", imageUrl, memberId);
    }

    public void validatePlaceImageUrl(String imageUrl, String kakaoPlaceId) {
        String key = extractKeyFromImageUrl(imageUrl);
        String expectedPrefix = "%s/%s/".formatted(S3Folder.STATIC_PLACE.getPath(), kakaoPlaceId);
        if (!key.startsWith(expectedPrefix)) {
            log.warn("해당 장소의 사진 경로가 아닌 URL 요청: key={}, kakaoPlaceId={}", key, kakaoPlaceId);
            throw new CustomException(ImageErrorCode.INVALID_IMAGE_URL_FORMAT);
        }
    }

    // 이벤트는 postId로 키를 묶지 않으므로 폴더 prefix만 확인한다.
    public void validateEventImageUrl(String imageUrl) {
        String key = extractKeyFromImageUrl(imageUrl);
        if (!key.startsWith(STATIC_EVENT_DELETE_PREFIX)) {
            log.warn("이벤트 사진 경로가 아닌 URL 요청: key={}", key);
            throw new CustomException(ImageErrorCode.INVALID_IMAGE_URL_FORMAT);
        }
    }

    // 쿼리·프래그먼트가 붙으면 실제로는 같은 객체를 가리켜도 문자열 비교(ex. 이전/새 imageUrl 비교)에서
    // 다른 이미지로 오인되어 교체·삭제 로직이 엉뚱한 객체를 지울 수 있으므로, 정규형이 아닌 URL은 받지 않는다.
    private String extractKeyFromImageUrl(String imageUrl) {
        String prefix = "https://%s.s3.%s.amazonaws.com/".formatted(bucketName, region);
        if (!imageUrl.startsWith(prefix)) {
            throw new CustomException(ImageErrorCode.INVALID_IMAGE_URL_FORMAT);
        }
        if (imageUrl.indexOf('?') >= 0 || imageUrl.indexOf('#') >= 0) {
            log.warn("쿼리 또는 프래그먼트가 포함된 이미지 URL 요청: imageUrl={}", imageUrl);
            throw new CustomException(ImageErrorCode.INVALID_IMAGE_URL_FORMAT);
        }
        return imageUrl.substring(prefix.length());
    }

    // key 형식: images/uploads/{folder}/{memberId}/... (PROFILE) 또는 .../{memberId}/{journalId}/... (JOURNAL)
    // memberId는 폴더 종류와 무관하게 항상 4번째 세그먼트(index 3)에 위치한다.
    private void validateOwnership(String key, Long memberId) {
        String[] segments = key.split("/");
        boolean owned = segments.length > 3 && segments[3].equals(String.valueOf(memberId));
        if (!owned) {
            throw new CustomException(ImageErrorCode.IMAGE_ACCESS_DENIED);
        }
    }

    /** S3 객체 키 생성
     * PROFILE: images/uploads/profile/{memberId}/{uuid}.{ext}
     * JOURNAL: images/uploads/journal/{memberId}/{journalId}/{uuid}.{ext}
     * STATIC_PLACE: images/static/places/{kakaoPlaceId}/{uuid}.{ext}
     * EVENT: images/static/events/{uuid}.{ext}
     */
    private String createS3Key(S3Folder folder, Long memberId, Long journalId,
                               String kakaoPlaceId, String extension) {

        String uuid = UUID.randomUUID().toString();

        return switch (folder) {
            case PROFILE -> {
                requireMemberId(memberId);
                yield "%s/%d/%s.%s".formatted(folder.getPath(), memberId, uuid, extension);
            }
            case JOURNAL -> {
                requireMemberId(memberId);
                yield (journalId != null)
                        ? "%s/%d/%d/%s.%s".formatted(folder.getPath(), memberId, journalId, uuid, extension)
                        : "%s/%d/%s.%s".formatted(folder.getPath(), memberId, uuid, extension);
                        // journalId 없으면: images/uploads/journal/{memberId}/{uuid}.ext
            }
            case STATIC_PLACE -> {
                // 키가 카카오 place id 기준이라 장소가 저장되기 전에도 만들 수 있다. 값은 검색 단계에서 확보된다.
                if (!StringUtils.hasText(kakaoPlaceId)) {
                    log.warn("kakaoPlaceId 없이 장소 사진 presigned URL 요청");
                    throw new CustomException(ImageErrorCode.MISSING_KAKAO_PLACE_ID);
                }
                yield "%s/%s/%s.%s".formatted(folder.getPath(), kakaoPlaceId, uuid, extension);
            }
            case EVENT -> "%s/%s.%s".formatted(folder.getPath(), uuid, extension);
        };
    }

    private void requireMemberId(Long memberId) {
        if (memberId == null) {
            log.warn("memberId 없이 presigned URL 요청");
            throw new CustomException(ImageErrorCode.MISSING_MEMBER_ID);
        }
    }

    // 확장자 추출
    private String getExtension(String fileName) {
        if (!fileName.contains(".") || fileName.endsWith(".")) {
            throw new CustomException(ImageErrorCode.INVALID_FILE_NAME);
        }

        return fileName.substring(fileName.lastIndexOf(".") + 1).toLowerCase();
    }

    private String mapContentType(String extension) {
        return switch (extension) {
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            case "webp" -> "image/webp";
            case "gif" -> "image/gif";
            default -> {
                throw new CustomException(ImageErrorCode.UNSUPPORTED_FILE_EXTENSION);
            }
        };
    }

    private void validateAdminUploadPermission(S3Folder folder, Long memberId) {
        if (!ADMIN_ONLY_FOLDERS.contains(folder)) {
            return;
        }
        requireMemberId(memberId);
        adminGuard.requireAdmin(memberId);
    }

    // JOURNAL 폴더 요청일 때만 journalId 소유권을 검증한다.
    // PROFILE 등 journalId를 안 쓰는 폴더는 건드리지 않는다.
    private void validateJournalOwnership(S3Folder folder, Long memberId, Long journalId) {
        if (folder != S3Folder.JOURNAL || journalId == null ) {
            // 여행일지 신규 작성 플로우 — 사진을 먼저 올리고 journal은 나중에 생성되므로
            // 아직 존재하지 않는 journalId에 대한 소유권 검증은 건너뛴다.
            return;
        }

        boolean owned = journalRepository.existsByIdAndMember_Id(journalId, memberId);

        if (!owned) {
            throw new CustomException(ImageErrorCode.JOURNAL_ACCESS_DENIED);
        }
    }
}
