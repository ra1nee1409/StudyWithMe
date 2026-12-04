package com.studywithme.service.impl;

import com.studywithme.chat.mongo.CuocTroChuyenMongo;
import com.studywithme.chat.mongo.TinNhanMongo;
import com.studywithme.dto.chat.CuocTroChuyenDto;
import com.studywithme.dto.chat.GuiTinNhanRequest;
import com.studywithme.dto.chat.TinNhanDto;
import com.studywithme.entity.NguoiDung;
import com.studywithme.entity.enums.shared.LoaiTinNhan;
import com.studywithme.exception.ResourceNotFoundException;
import com.studywithme.repository.NguoiDungRepository;
import com.studywithme.repository.mongo.CuocTroChuyenMongoRepository;
import com.studywithme.repository.mongo.TinNhanMongoRepository;
import com.studywithme.service.ChatMongoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class ChatMongoServiceImpl implements ChatMongoService {

    private final CuocTroChuyenMongoRepository cuocTroChuyenMongoRepository;
    private final TinNhanMongoRepository tinNhanMongoRepository;
    private final NguoiDungRepository nguoiDungRepository;
    private final com.studywithme.repository.HoSoGiangVienRepository hoSoGiangVienRepository;
    private final SimpMessagingTemplate messagingTemplate;
    private final com.studywithme.service.ThongBaoService thongBaoService;

    @Override
    public TinNhanDto guiTinNhan(Long nguoiGuiId, GuiTinNhanRequest request) {
        if (nguoiGuiId.equals(request.getNguoiNhanId())) {
            throw new IllegalArgumentException("Không thể gửi tin nhắn cho chính mình.");
        }

        NguoiDung nguoiGui = nguoiDungRepository.findById(nguoiGuiId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người gửi với ID: " + nguoiGuiId));

        NguoiDung nguoiNhan = nguoiDungRepository.findById(request.getNguoiNhanId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy người nhận với ID: " + request.getNguoiNhanId()));

        LoaiTinNhan loaiTinNhan = request.getLoaiTinNhan() != null ? request.getLoaiTinNhan() : LoaiTinNhan.VAN_BAN;
        if (loaiTinNhan == LoaiTinNhan.VAN_BAN && (request.getNoiDung() == null || request.getNoiDung().isBlank())) {
            throw new IllegalArgumentException("Nội dung tin nhắn không được để trống.");
        }

        // 1. Tìm hoặc tạo cuộc trò chuyện (chuẩn hóa cặp ID tăng dần để khớp unique
        // compound index)
        CuocTroChuyenMongo cuocTroChuyen = findOrCreateCanonicalConversation(nguoiGui, nguoiNhan);

        // 2. Tạo tin nhắn mới trên MongoDB
        Map<String, Object> duLieuDinhKem = request.getDuLieuDinhKem();
        if (loaiTinNhan == LoaiTinNhan.DE_XUAT_CA_HOC) {
            Map<String, Object> proposalMeta = duLieuDinhKem != null ? new java.util.HashMap<>(duLieuDinhKem)
                    : new java.util.HashMap<>();
            // Gắn đúng HoSoGiangVien.id của bên là gia sư để học viên bấm "Chấp nhận & Đặt
            // ca" không bị nhầm NguoiDung.id
            hoSoGiangVienRepository.findByNguoiDungId(nguoiGuiId)
                    .or(() -> hoSoGiangVienRepository.findByNguoiDungId(request.getNguoiNhanId()))
                    .ifPresent(gv -> proposalMeta.put("giangVienId", gv.getId()));
            duLieuDinhKem = proposalMeta;
        }

        String previewContent = (loaiTinNhan == LoaiTinNhan.DE_XUAT_CA_HOC)
                ? "[Đề xuất ca học 1-1]"
                : (request.getNoiDung() != null ? request.getNoiDung().trim() : "");

        TinNhanMongo tinNhan = TinNhanMongo.builder()
                .cuocTroChuyenId(cuocTroChuyen.getId())
                .nguoiGuiId(nguoiGuiId)
                .tenNguoiGui(nguoiGui.getHoTen())
                .avatarNguoiGui(nguoiGui.getAnhDaiDien())
                .nguoiNhanId(request.getNguoiNhanId())
                .noiDung(previewContent)
                .loaiTinNhan(loaiTinNhan)
                .duLieuDinhKem(duLieuDinhKem)
                .daDoc(false)
                .thoiGianGui(LocalDateTime.now())
                .build();

        TinNhanMongo savedMessage = tinNhanMongoRepository.save(tinNhan);

        // 3. Cập nhật preview cuộc trò chuyện
        cuocTroChuyen.setTinNhanCuoi(previewContent);
        cuocTroChuyen.setThoiGianTinNhanCuoi(savedMessage.getThoiGianGui());
        cuocTroChuyen.setNgayCapNhat(LocalDateTime.now());

        if (Objects.equals(cuocTroChuyen.getNguoiDung1Id(), request.getNguoiNhanId())) {
            cuocTroChuyen.setSoTinChuaDocUser1(cuocTroChuyen.getSoTinChuaDocUser1() + 1);
        } else {
            cuocTroChuyen.setSoTinChuaDocUser2(cuocTroChuyen.getSoTinChuaDocUser2() + 1);
        }
        cuocTroChuyenMongoRepository.save(cuocTroChuyen);

        TinNhanDto resultDto = mapToTinNhanDto(savedMessage, nguoiGuiId);
        TinNhanDto broadcastDto = mapToTinNhanDto(savedMessage, null);
        TinNhanDto recipientDto = mapToTinNhanDto(savedMessage, request.getNguoiNhanId());

        // 4. Phát tán tin nhắn thời gian thực qua WebSocket STOMP (0s delay)
        try {
            messagingTemplate.convertAndSend("/topic/conversations/" + cuocTroChuyen.getId(), broadcastDto);
            messagingTemplate.convertAndSend("/topic/users/" + request.getNguoiNhanId() + "/messages", recipientDto);
            messagingTemplate.convertAndSend("/topic/users/" + request.getNguoiNhanId() + "/conversations",
                    layDanhSachCuocTroChuyen(request.getNguoiNhanId()));
            messagingTemplate.convertAndSend("/topic/users/" + nguoiGuiId + "/conversations",
                    layDanhSachCuocTroChuyen(nguoiGuiId));
        } catch (Exception e) {
            log.warn("Không thể gửi tin nhắn qua WebSocket: {}", e.getMessage());
        }

        // 5. Bắn In-app Notification cho người nhận
        try {
            String notificationContent = loaiTinNhan == LoaiTinNhan.DE_XUAT_CA_HOC
                    ? "Đã gửi một đề xuất ca học kèm 1-1 cho bạn."
                    : (previewContent.length() > 60
                            ? previewContent.substring(0, 60) + "..."
                            : previewContent);

            thongBaoService.taoThongBao(
                    request.getNguoiNhanId(),
                    "Tin nhắn mới từ " + nguoiGui.getHoTen(),
                    notificationContent,
                    com.studywithme.entity.enums.shared.LoaiThongBao.TIN_NHAN_MOI,
                    "/chat?userId=" + nguoiGuiId);
        } catch (Exception e) {
            log.warn("Không thể tạo thông báo tin nhắn mới: {}", e.getMessage());
        }

        return resultDto;
    }

    @Override
    public List<CuocTroChuyenDto> layDanhSachCuocTroChuyen(Long currentUserId) {
        List<CuocTroChuyenMongo> list = cuocTroChuyenMongoRepository.findAllByUserId(currentUserId);
        List<CuocTroChuyenDto> dtos = new ArrayList<>();

        for (CuocTroChuyenMongo c : list) {
            boolean isUser1 = Objects.equals(c.getNguoiDung1Id(), currentUserId);
            Long doiPhuongId = isUser1 ? c.getNguoiDung2Id() : c.getNguoiDung1Id();
            String tenDoiPhuong = isUser1 ? c.getTenNguoiDung2() : c.getTenNguoiDung1();
            String avatarDoiPhuong = isUser1 ? c.getAvatarNguoiDung2() : c.getAvatarNguoiDung1();
            int unread = isUser1 ? c.getSoTinChuaDocUser1() : c.getSoTinChuaDocUser2();

            dtos.add(CuocTroChuyenDto.builder()
                    .id(c.getId())
                    .doiPhuongId(doiPhuongId)
                    .tenDoiPhuong(tenDoiPhuong)
                    .avatarDoiPhuong(avatarDoiPhuong)
                    .tinNhanCuoi(c.getTinNhanCuoi())
                    .thoiGianTinNhanCuoi(c.getThoiGianTinNhanCuoi())
                    .soTinChuaDoc(unread)
                    .build());
        }

        dtos.sort((a, b) -> {
            if (a.getThoiGianTinNhanCuoi() == null && b.getThoiGianTinNhanCuoi() == null)
                return 0;
            if (a.getThoiGianTinNhanCuoi() == null)
                return 1;
            if (b.getThoiGianTinNhanCuoi() == null)
                return -1;
            return b.getThoiGianTinNhanCuoi().compareTo(a.getThoiGianTinNhanCuoi());
        });

        return dtos;
    }

    @Override
    public List<TinNhanDto> layLichSuTinNhan(Long currentUserId, String cuocTroChuyenId) {
        CuocTroChuyenMongo conv = cuocTroChuyenMongoRepository.findById(cuocTroChuyenId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cuộc trò chuyện"));

        if (!Objects.equals(conv.getNguoiDung1Id(), currentUserId)
                && !Objects.equals(conv.getNguoiDung2Id(), currentUserId)) {
            throw new AccessDeniedException("Bạn không có quyền truy cập cuộc trò chuyện này.");
        }

        List<TinNhanMongo> messages = tinNhanMongoRepository
                .findByCuocTroChuyenIdOrderByThoiGianGuiAsc(cuocTroChuyenId);
        return messages.stream().map(m -> mapToTinNhanDto(m, currentUserId)).toList();
    }

    @Override
    public int danhDauDaDoc(Long currentUserId, String cuocTroChuyenId) {
        CuocTroChuyenMongo conv = cuocTroChuyenMongoRepository.findById(cuocTroChuyenId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cuộc trò chuyện"));

        if (!Objects.equals(conv.getNguoiDung1Id(), currentUserId)
                && !Objects.equals(conv.getNguoiDung2Id(), currentUserId)) {
            throw new AccessDeniedException("Bạn không có quyền đánh dấu đã đọc cuộc trò chuyện này.");
        }

        List<TinNhanMongo> unreadList = tinNhanMongoRepository
                .findByCuocTroChuyenIdAndNguoiNhanIdAndDaDocFalse(cuocTroChuyenId, currentUserId);

        if (!unreadList.isEmpty()) {
            for (TinNhanMongo m : unreadList) {
                m.setDaDoc(true);
            }
            tinNhanMongoRepository.saveAll(unreadList);
        }

        boolean isUser1 = Objects.equals(conv.getNguoiDung1Id(), currentUserId);
        int currentUnread = isUser1 ? conv.getSoTinChuaDocUser1() : conv.getSoTinChuaDocUser2();
        if (currentUnread > 0) {
            if (isUser1) {
                conv.setSoTinChuaDocUser1(0);
            } else {
                conv.setSoTinChuaDocUser2(0);
            }
            cuocTroChuyenMongoRepository.save(conv);
        }

        if (!unreadList.isEmpty()) {
            try {
                messagingTemplate.convertAndSend("/topic/conversations/" + cuocTroChuyenId + "/seen",
                        (Object) Map.of("cuocTroChuyenId", cuocTroChuyenId, "readerId", currentUserId));
                messagingTemplate.convertAndSend("/topic/users/" + currentUserId + "/conversations",
                        (Object) layDanhSachCuocTroChuyen(currentUserId));
            } catch (Exception e) {
                log.warn("Không thể phát tán sự kiện đã đọc qua WebSocket: {}", e.getMessage());
            }
        }

        return unreadList.size();
    }

    @Override
    public CuocTroChuyenDto layHoacTaoCuocTroChuyen(Long currentUserId, Long targetUserId) {
        if (currentUserId.equals(targetUserId)) {
            throw new IllegalArgumentException("Không thể tạo cuộc trò chuyện với chính mình.");
        }

        NguoiDung me = nguoiDungRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông tin của bạn"));

        NguoiDung target = nguoiDungRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng đối phương"));

        CuocTroChuyenMongo conv = findOrCreateCanonicalConversation(me, target);

        boolean isUser1 = Objects.equals(conv.getNguoiDung1Id(), currentUserId);
        return CuocTroChuyenDto.builder()
                .id(conv.getId())
                .doiPhuongId(targetUserId)
                .tenDoiPhuong(target.getHoTen())
                .avatarDoiPhuong(target.getAnhDaiDien())
                .tinNhanCuoi(conv.getTinNhanCuoi())
                .thoiGianTinNhanCuoi(conv.getThoiGianTinNhanCuoi())
                .soTinChuaDoc(isUser1 ? conv.getSoTinChuaDocUser1() : conv.getSoTinChuaDocUser2())
                .build();
    }

    private CuocTroChuyenMongo findOrCreateCanonicalConversation(NguoiDung uA, NguoiDung uB) {
        return cuocTroChuyenMongoRepository
                .findConversationBetweenUsers(uA.getId(), uB.getId())
                .orElseGet(() -> {
                    NguoiDung first = uA.getId() < uB.getId() ? uA : uB;
                    NguoiDung second = uA.getId() < uB.getId() ? uB : uA;
                    CuocTroChuyenMongo newConv = CuocTroChuyenMongo.builder()
                            .nguoiDung1Id(first.getId())
                            .tenNguoiDung1(first.getHoTen())
                            .avatarNguoiDung1(first.getAnhDaiDien())
                            .nguoiDung2Id(second.getId())
                            .tenNguoiDung2(second.getHoTen())
                            .avatarNguoiDung2(second.getAnhDaiDien())
                            .ngayTao(LocalDateTime.now())
                            .build();
                    try {
                        return cuocTroChuyenMongoRepository.save(newConv);
                    } catch (DuplicateKeyException ex) {
                        return cuocTroChuyenMongoRepository.findConversationBetweenUsers(uA.getId(), uB.getId())
                                .orElseThrow(() -> ex);
                    }
                });
    }

    private TinNhanDto mapToTinNhanDto(TinNhanMongo m, Long currentUserId) {
        return TinNhanDto.builder()
                .id(m.getId())
                .cuocTroChuyenId(m.getCuocTroChuyenId())
                .nguoiGuiId(m.getNguoiGuiId())
                .tenNguoiGui(m.getTenNguoiGui())
                .avatarNguoiGui(m.getAvatarNguoiGui())
                .nguoiNhanId(m.getNguoiNhanId())
                .noiDung(m.getNoiDung())
                .loaiTinNhan(m.getLoaiTinNhan())
                .duLieuDinhKem(m.getDuLieuDinhKem())
                .daDoc(m.isDaDoc())
                .thoiGianGui(m.getThoiGianGui())
                .laTinNhanCuaToi(Objects.equals(m.getNguoiGuiId(), currentUserId))
                .build();
    }
}
