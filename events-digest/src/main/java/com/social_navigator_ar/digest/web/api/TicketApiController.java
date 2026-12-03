package com.social_navigator_ar.digest.web.api;

import com.social_navigator_ar.digest.integration.CurrentUserProvider;
import com.social_navigator_ar.digest.integration.DigestUser;
import com.social_navigator_ar.digest.service.QrCodeService;
import com.social_navigator_ar.digest.service.TicketViewService;
import com.social_navigator_ar.digest.web.dto.TicketDto;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Билеты обычного пользователя: список «Мои билеты» и QR-код.
 */
@RestController
@RequestMapping("/api/digest")
public class TicketApiController {

    private final TicketViewService ticketViewService;
    private final QrCodeService qrCodeService;
    private final CurrentUserProvider currentUserProvider;

    public TicketApiController(TicketViewService ticketViewService,
                               QrCodeService qrCodeService,
                               CurrentUserProvider currentUserProvider) {
        this.ticketViewService = ticketViewService;
        this.qrCodeService = qrCodeService;
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping("/me/tickets")
    public List<TicketDto> myTickets() {
        DigestUser user = currentUserProvider.require();
        return ticketViewService.myTickets(user.userId());
    }

    /** QR-код билета (доступен владельцу и организатору). */
    @GetMapping(value = "/tickets/{code}/qr.png", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> qr(@PathVariable String code) {
        DigestUser user = currentUserProvider.require();
        TicketDto ticket = ticketViewService.requireAccessible(code, user.userId());
        String content = "/digest/t/" + ticket.code();
        byte[] png = qrCodeService.generatePng(content);
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(png);
    }
}
