package iuh.fit.se.hotelmanagement_be.modular.auth.services.impl;

import iuh.fit.se.hotelmanagement_be.modular.auth.entities.Customer;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.text.NumberFormat;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.List;
import java.util.Locale;

@Slf4j
@Service
public class EmailService {
    public record BookingServiceEmailDetail(String name, int quantity, BigDecimal unitPrice) {}

    public record CheckoutInvoiceServiceDetail(String name, int quantity, BigDecimal lineTotal) {}

    public record CheckoutInvoiceRoomDetail(
            String roomNumber,
            LocalDateTime checkIn,
            LocalDateTime checkOut,
            boolean cancelled,
            BigDecimal roomAmount,
            List<CheckoutInvoiceServiceDetail> services,
            BigDecimal surchargeAmount,
            BigDecimal totalAmount) {}

    public record CheckoutInvoiceDetails(
            String orderId,
            LocalDateTime checkoutTime,
            List<CheckoutInvoiceRoomDetail> rooms,
            BigDecimal roomTotal,
            BigDecimal serviceTotal,
            BigDecimal surchargeTotal,
            BigDecimal discountTotal,
            BigDecimal totalAmount,
            BigDecimal paidAmount,
            BigDecimal remainingAmount) {}

    public record BookingRoomEmailDetail(
            String roomNumber,
            LocalDateTime checkIn,
            LocalDateTime checkOut,
            long nights,
            BigDecimal roomAmount,
            List<BookingServiceEmailDetail> services) {}

    public record BookingPriceSummary(
            BigDecimal roomTotal,
            BigDecimal serviceTotal,
            BigDecimal surchargeTotal,
            BigDecimal roomDiscount,
            BigDecimal serviceDiscount,
            BigDecimal totalDiscount,
            BigDecimal finalAmount) {
        public BigDecimal subtotal() {
                return zeroIfNullAmount(roomTotal)
                        .add(zeroIfNullAmount(serviceTotal))
                        .add(zeroIfNullAmount(surchargeTotal));
            }

            public BigDecimal totalSavings() {
                return zeroIfNullAmount(roomDiscount)
                        .add(zeroIfNullAmount(serviceDiscount))
                        .add(zeroIfNullAmount(totalDiscount));
        }
    }

    private static final DateTimeFormatter BOOKING_DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @Autowired
    private JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String systemSupportEmail;

    public void sendContactInquiryEmail(
            String customerName,
            String customerEmail,
            String customerPhone,
            String branchName,
            String subject,
            String message,
            String targetRecipientEmail) {
        String safeBranch = (branchName == null || branchName.isBlank()) ? "Toàn hệ thống Sen Việt" : branchName.trim();
        String safeSubject = (subject == null || subject.isBlank()) ? "Thắc mắc & Góp ý từ khách hàng" : subject.trim();
        String recipient = (targetRecipientEmail != null && !targetRecipientEmail.isBlank())
                ? targetRecipientEmail.trim()
                : systemSupportEmail;

        if (recipient != null && !recipient.isBlank()) {
            String staffPlain = "Khách hàng: " + customerName + "\n"
                    + "Email: " + customerEmail + "\n"
                    + "SĐT: " + customerPhone + "\n"
                    + "Chi nhánh: " + safeBranch + "\n"
                    + "Tiêu đề: " + safeSubject + "\n\n"
                    + "Nội dung:\n" + message;
            String staffRows = invoiceSummaryRow("Khách hàng", customerName, false)
                    + invoiceSummaryRow("Email", customerEmail, false)
                    + invoiceSummaryRow("Số điện thoại", customerPhone, false)
                    + invoiceSummaryRow("Chi nhánh", safeBranch, false)
                    + invoiceSummaryRow("Tiêu đề", safeSubject, false);
            String staffContent = section("Thông tin khách hàng liên hệ", staffRows)
                    + section("Nội dung thắc mắc / góp ý", "<p style=\"margin:0\">" + htmlLines(message) + "</p>");
            sendBrandedEmail(
                    recipient,
                    "[Liên hệ & Góp ý] " + safeSubject + " - " + customerName,
                    "LIÊN HỆ KHÁCH HÀNG",
                    "Thư góp ý / thắc mắc mới",
                    staffPlain,
                    "Sen Việt",
                    staffContent);
        }

        if (customerEmail != null && !customerEmail.isBlank()) {
            String ackPlain = "Kính gửi " + customerName + ",\n"
                    + "Sen Việt Hotels & Resorts đã nhận được thắc mắc/góp ý của quý khách về " + safeBranch + ".\n"
                    + "Nội dung: " + message + "\n\n"
                    + "Bộ phận CSKH sẽ phản hồi qua email hoặc số điện thoại " + customerPhone + " trong thời gian sớm nhất.";
            String ackRows = invoiceSummaryRow("Chi nhánh tiếp nhận", safeBranch, false)
                    + invoiceSummaryRow("Tiêu đề", safeSubject, false)
                    + invoiceSummaryRow("Số điện thoại phản hồi", customerPhone, false);
            String ackContent = paragraph("Kính gửi " + customerName + ", cảm ơn quý khách đã gửi thắc mắc & góp ý tới Sen Việt Hotels & Resorts.")
                    + section("Chi tiết yêu cầu đã tiếp nhận", ackRows)
                    + section("Nội dung đã gửi", "<p style=\"margin:0\">" + htmlLines(message) + "</p>")
                    + notice("Trạng thái tiếp nhận", "Đội ngũ CSKH đã nhận được email và sẽ phản hồi quý khách trong thời gian sớm nhất.", "#eff6ff", "#1e3a8a");
            sendBrandedEmail(
                    customerEmail,
                    "Xác nhận tiếp nhận góp ý - Sen Việt Hotels & Resorts",
                    "CHĂM SÓC KHÁCH HÀNG",
                    "Đã tiếp nhận thư góp ý của quý khách",
                    ackPlain,
                    "Sen Việt",
                    ackContent);
        }
    }

    public void sendOtpEmail(String email, String otpCode) {
        String subject = "Mã xác thực tài khoản";
        String plain = "Mã xác thực của bạn: " + otpCode;
        String content = "<p style=\"margin:0 0 18px;color:#475569;font-size:15px;line-height:1.7\">"
                + "Sử dụng mã bên dưới để tiếp tục. Vui lòng không chia sẻ mã này với người khác.</p>"
                + "<div style=\"padding:18px;text-align:center;border-radius:12px;background:#eff6ff;"
                + "color:#1d4ed8;font-size:30px;font-weight:800;letter-spacing:8px\">"
                + escapeHtml(otpCode) + "</div>";
        sendBrandedEmail(email, subject, "BẢO MẬT TÀI KHOẢN", "Mã xác thực của bạn", plain,
                "Sen Việt", content);
    }

    public void sendPasswordResetLinkEmail(String email, String resetUrl) {
        String subject = "Liên kết đặt lại mật khẩu";
        String plain = "Sử dụng liên kết sau để đặt lại mật khẩu (có hiệu lực trong 30 phút):\n"
                + resetUrl + "\n\nNếu bạn không yêu cầu đặt lại mật khẩu, hãy bỏ qua email này.";
        String content = paragraph("Chúng tôi nhận được yêu cầu đặt lại mật khẩu cho tài khoản của bạn.")
                + "<p style=\"margin:0 0 20px;text-align:center\">"
                + "<a href=\"" + escapeHtml(resetUrl) + "\" style=\"display:inline-block;padding:13px 22px;"
                + "border-radius:9px;background:#1d4ed8;color:#ffffff;font-size:14px;font-weight:700;text-decoration:none\">"
                + "Đặt lại mật khẩu</a></p>"
                + paragraph("Liên kết chỉ sử dụng một lần và sẽ hết hạn sau 30 phút. Nếu bạn không yêu cầu, hãy bỏ qua email này.");
        sendBrandedEmail(email, subject, "BẢO MẬT TÀI KHOẢN", "Đặt lại mật khẩu", plain,
                "Sen Việt", content);
    }

    private static final String TEMP_PASSWORD_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789";
    private static final int TEMP_PASSWORD_LENGTH = 8;
    private static final SecureRandom TEMP_PASSWORD_RANDOM = new SecureRandom();

    public static String generateTemporaryPassword() {
        StringBuilder password = new StringBuilder(TEMP_PASSWORD_LENGTH);
        for (int i = 0; i < TEMP_PASSWORD_LENGTH; i++) {
            password.append(TEMP_PASSWORD_CHARS.charAt(TEMP_PASSWORD_RANDOM.nextInt(TEMP_PASSWORD_CHARS.length())));
        }
        return password.toString();
    }

    public void sendTemporaryPasswordEmail(String email, String temporaryPassword) {
        String subject = "Mật khẩu mới cho tài khoản Sen Việt";
        String plain = "Mật khẩu mới của bạn: " + temporaryPassword + "\n"
                + "Vui lòng đăng nhập và đổi mật khẩu này ngay. Nếu bạn không yêu cầu cấp lại mật khẩu, "
                + "hãy liên hệ quản trị viên.";
        String content = paragraph("Quản trị viên đã cấp lại mật khẩu cho tài khoản của bạn.")
                + "<div style=\"padding:18px;text-align:center;border-radius:12px;background:#eff6ff;"
                + "color:#1d4ed8;font-size:20px;font-weight:800;letter-spacing:1px;word-break:break-all\">"
                + escapeHtml(temporaryPassword) + "</div>"
                + paragraph("Vui lòng đăng nhập và đổi mật khẩu này ngay. Nếu bạn không yêu cầu cấp lại mật khẩu, hãy liên hệ quản trị viên.");
        sendBrandedEmail(email, subject, "BẢO MẬT TÀI KHOẢN", "Mật khẩu mới", plain,
                "Sen Việt", content);
    }

    public void sendBookingCancellationRequestedEmail(
            String email,
            String customerName,
            String bookingId,
            String hotelName,
            String bookingChannel,
            String bookingDetails,
            String refundAmount,
            boolean refundExpected,
            boolean cashRefundCompleted) {
        String subject = "Xác nhận yêu cầu hủy booking " + bookingId;
        String greeting = greeting(customerName);
        StringBuilder body = new StringBuilder()
                .append("Kính gửi ").append(greeting).append(",\n\n")
                .append("Khách sạn đã tiếp nhận yêu cầu hủy booking ").append(bookingId).append(".\n")
                .append("Khách sạn: ").append(hotelName).append("\n")
                .append("Loại booking: ").append(bookingChannel).append("\n")
                .append("Chi tiết đặt phòng:\n").append(bookingDetails).append("\n");
        if (refundExpected) {
            if (cashRefundCompleted) {
                body.append("Số tiền đã hoàn trực tiếp bằng tiền mặt: ").append(refundAmount).append("\n");
            } else {
                body.append("Số tiền dự kiến hoàn: ").append(refundAmount).append("\n")
                        .append("Yêu cầu hoàn tiền sẽ được xử lý trong vòng 1–3 ngày. ")
                        .append("Khách sạn sẽ gửi email thông báo khi đã hoàn tiền.\n");
            }
        } else {
            body.append("Yêu cầu hủy đã được ghi nhận. Booking này không phát sinh khoản hoàn tiền.\n");
        }
        body.append("\nTrân trọng,\n").append(hotelName);
        StringBuilder content = new StringBuilder()
                .append(paragraph("Kính gửi " + greeting + ", khách sạn đã tiếp nhận yêu cầu hủy đặt phòng của quý khách."))
                .append(detailRow("Mã booking", bookingId, true))
                .append(detailRow("Khách sạn", hotelName, false))
                .append(detailRow("Loại booking", bookingChannel, false))
                .append(section("Chi tiết đặt phòng", htmlLines(bookingDetails)));
        if (refundExpected && cashRefundCompleted) {
            content.append(notice("Đã hoàn tiền", "Số tiền đã hoàn trực tiếp bằng tiền mặt: " + refundAmount, "#ecfdf5", "#047857"));
        } else if (refundExpected) {
            content.append(notice("Đang xử lý hoàn tiền",
                    "Số tiền dự kiến hoàn: " + refundAmount
                            + ". Yêu cầu hoàn tiền sẽ được xử lý trong vòng 1–3 ngày. Khách sạn sẽ gửi email khi hoàn tất.",
                    "#fffbeb", "#b45309"));
        } else {
            content.append(notice("Đã ghi nhận yêu cầu hủy",
                    "Booking này không phát sinh khoản hoàn tiền.", "#f1f5f9", "#475569"));
        }
        sendBrandedEmail(email, subject, "CẬP NHẬT ĐẶT PHÒNG", "Yêu cầu hủy đã được tiếp nhận",
                body.toString(), hotelName, content.toString());
    }

    public void sendRefundCompletedEmail(
            String email,
            String customerName,
            String bookingId,
            String hotelName,
            String refundAmount,
            String refundReference) {
        String subject = "Đã hoàn tiền booking " + bookingId;
        String greeting = greeting(customerName);
        StringBuilder body = new StringBuilder()
                .append("Kính gửi ").append(greeting).append(",\n\n")
                .append("Khách sạn đã hoàn tiền cho booking ").append(bookingId).append(".\n")
                .append("Khách sạn: ").append(hotelName).append("\n")
                .append("Số tiền đã hoàn: ").append(refundAmount).append("\n");
        StringBuilder content = new StringBuilder()
                .append(paragraph("Kính gửi " + greeting + ", khoản hoàn tiền cho booking của quý khách đã được thực hiện."))
                .append(detailRow("Mã booking", bookingId, false))
                .append(detailRow("Khách sạn", hotelName, false))
                .append(detailRow("Số tiền đã hoàn", refundAmount, true));
        if (refundReference != null && !refundReference.isBlank()) {
            body.append("Mã giao dịch / ghi chú: ").append(refundReference.trim()).append("\n");
            content.append(detailRow("Mã giao dịch / ghi chú", refundReference.trim(), false));
        }
        body.append("\nTrân trọng,\n").append(hotelName);
        sendBrandedEmail(email, subject, "HOÀN TIỀN THÀNH CÔNG", "Khoản hoàn tiền đã được thực hiện",
                body.toString(), hotelName, content.toString());
    }

    public String getCustomerEmail(Customer customer) {
        if (customer == null) {
            return null;
        }
        if (customer.getEmail() != null && !customer.getEmail().isBlank()) {
            return customer.getEmail().trim();
        }
        if (customer.getAccount() != null
                && customer.getAccount().getEmail() != null
                && !customer.getAccount().getEmail().isBlank()) {
            return customer.getAccount().getEmail().trim();
        }
        return null;
    }

    @Async("emailTaskExecutor")
    public void sendBookingCreatedEmail(
            String email,
            String customerName,
            String bookingId,
            String hotelName,
            List<BookingRoomEmailDetail> bookingDetails,
            BookingPriceSummary priceSummary,
            String promotionName,
            String promotionCode,
            boolean paymentDueWithinFiveMinutes) {
        sendBookingCreatedEmail(
                email, customerName, bookingId, hotelName, bookingDetails,
                priceSummary, promotionName, promotionCode, paymentDueWithinFiveMinutes, 5);
    }

    @Async("emailTaskExecutor")
    public void sendBookingCreatedEmail(
            String email,
            String customerName,
            String bookingId,
            String hotelName,
            List<BookingRoomEmailDetail> bookingDetails,
            BookingPriceSummary priceSummary,
            String promotionName,
            String promotionCode,
            boolean paymentDueWithinFiveMinutes,
            int paymentTimeoutMinutes) {
        int effectiveTimeout = paymentTimeoutMinutes >= 1 ? paymentTimeoutMinutes : 5;
        String subject = "Xác nhận đặt phòng " + bookingId;
        String plainBookingDetails = bookingDetails.stream()
                .map(detail -> "Phòng " + valueOrDash(detail.roomNumber())
                        + " | Check-in: " + formatBookingDateTime(detail.checkIn())
                        + " | Check-out: " + formatBookingDateTime(detail.checkOut())
                        + " | " + detail.nights() + " đêm"
                        + " | Tiền phòng: " + formatAmount(detail.roomAmount())
                        + plainServices(detail.services()))
                .reduce((first, next) -> first + "\n" + next)
                .orElse("Chưa có thông tin phòng");
        StringBuilder plain = new StringBuilder()
                .append("Kính gửi ").append(greeting(customerName)).append(",\n\n")
                .append("Booking của quý khách đã được tạo thành công.\n")
                .append("Mã booking: ").append(bookingId).append("\n")
                .append("Khách sạn: ").append(hotelName).append("\n")
                .append("Chi tiết đặt phòng:\n").append(plainBookingDetails).append("\n");
        if (promotionCode != null && !promotionCode.isBlank()) {
            plain.append("Khuyến mãi: ").append(valueOrDash(promotionName))
                    .append(" (").append(promotionCode).append(")\n");
        }
        appendBookingPriceSummaryPlain(plain, priceSummary);
        if (paymentDueWithinFiveMinutes) {
            plain.append("\nLưu ý: Vui lòng thanh toán trong vòng ").append(effectiveTimeout).append(" phút kể từ thời điểm tạo booking để giữ phòng. "
                    + "Sau thời gian này, booking có thể hết hạn và phòng được mở lại.\n");
        }
        plain.append("\nTrân trọng,\n").append(hotelName);
        StringBuilder content = new StringBuilder()
                .append(paragraph("Kính gửi " + greeting(customerName) + ", đặt phòng của quý khách đã được tạo thành công."))
                .append(detailRow("Mã booking", bookingId, true))
                .append(detailRow("Khách sạn", hotelName, false))
                .append(bookingRoomDetailsTable(bookingDetails))
                .append(bookingServicesTable(bookingDetails));
        if (promotionCode != null && !promotionCode.isBlank()) {
            content.append(detailRow("Khuyến mãi", valueOrDash(promotionName), false))
                    .append(detailRow("Mã khuyến mãi", promotionCode, false));
        }
        content.append(bookingPriceSummaryTable(priceSummary));
        if (paymentDueWithinFiveMinutes) {
            content.append(notice(
                    "Lưu ý để giữ phòng",
                    "Vui lòng thanh toán trong vòng " + effectiveTimeout + " phút kể từ thời điểm tạo booking. Sau thời gian này, booking có thể hết hạn và phòng được mở lại.",
                    "#fff7ed",
                    "#9a3412"));
        }
        try {
            sendBrandedEmail(email, subject, "XÁC NHẬN ĐẶT PHÒNG", "Đặt phòng đã được ghi nhận",
                    plain.toString(), hotelName, content.toString());
            log.info("SMTP đã chấp nhận email xác nhận booking {} tới {}", bookingId, maskEmail(email));
        } catch (RuntimeException exception) {
            log.error("Không gửi được email xác nhận booking {}: {}", bookingId, exception.getMessage(), exception);
        }
    }

    @Async("emailTaskExecutor")
    public void sendPaymentReceivedEmail(
            String email,
            String customerName,
            String bookingId,
            String orderId,
            String hotelName,
            BigDecimal receivedAmount,
            BigDecimal paidAmount,
            BigDecimal remainingAmount,
            String paymentType,
            String paymentReference,
            LocalDateTime paidAt) {
        String subject = "Xác nhận thanh toán booking " + bookingId;
        StringBuilder body = new StringBuilder()
                .append("Kính gửi ").append(greeting(customerName)).append(",\n\n")
                .append("Khách sạn đã ghi nhận thanh toán cho booking ").append(bookingId).append(".\n")
                .append("Khách sạn: ").append(hotelName).append("\n")
                .append("Mã hóa đơn: ").append(orderId).append("\n")
                .append("Số tiền vừa thanh toán: ").append(formatAmount(receivedAmount)).append("\n")
                .append("Tổng đã thanh toán: ").append(formatAmount(paidAmount)).append("\n")
                .append("Số tiền còn lại: ").append(formatAmount(remainingAmount)).append("\n")
                .append("Phương thức: ").append(paymentType).append("\n");
        StringBuilder content = new StringBuilder()
                .append(paragraph("Kính gửi " + greeting(customerName) + ", khách sạn đã ghi nhận khoản thanh toán của quý khách."))
                .append(detailRow("Mã booking", bookingId, false))
                .append(detailRow("Mã hóa đơn", orderId, false))
                .append(detailRow("Số tiền vừa thanh toán", formatAmount(receivedAmount), true))
                .append(detailRow("Tổng đã thanh toán", formatAmount(paidAmount), false))
                .append(detailRow("Số tiền còn lại", formatAmount(remainingAmount), false))
                .append(detailRow("Phương thức", paymentType, false));
        if (paidAt != null) {
            body.append("Thời gian: ").append(paidAt).append("\n");
            content.append(detailRow("Thời gian", paidAt.toString(), false));
        }
        body.append("\nTrân trọng,\n").append(hotelName);
        try {
            sendBrandedEmail(email, subject, "XÁC NHẬN THANH TOÁN", "Thanh toán đã được ghi nhận",
                    body.toString(), hotelName, content.toString());
        } catch (RuntimeException exception) {
            log.error("Không gửi được email xác nhận thanh toán cho booking {}: {}", bookingId, exception.getMessage(), exception);
        }
    }

    public void sendCheckoutInvoiceEmail(
            String email,
            String customerName,
            String bookingId,
            String hotelName,
            CheckoutInvoiceDetails invoiceDetails) {
        String subject = "Hóa đơn checkout booking " + bookingId;
        StringBuilder plain = new StringBuilder()
                .append("Kính gửi ").append(greeting(customerName)).append(",\n\n")
                .append("Booking ").append(bookingId).append(" đã checkout hoàn tất.\n")
                .append("Khách sạn: ").append(hotelName).append("\n\n");
        appendCheckoutInvoicePlain(plain, invoiceDetails);
        plain.append("\nTrân trọng,\n").append(hotelName);
        String content = paragraph("Kính gửi " + greeting(customerName) + ", booking " + bookingId + " đã checkout hoàn tất.")
                + detailRow("Khách sạn", hotelName, false)
                + checkoutInvoiceHtml(invoiceDetails);
        sendBrandedEmail(email, subject, "HÓA ĐƠN CHECKOUT", "Cảm ơn quý khách đã lưu trú",
                plain.toString(), hotelName, content);
    }

    public void sendAfterCommit(String reference, Runnable emailAction) {
        Runnable safeEmailAction = () -> {
            try {
                emailAction.run();
            } catch (RuntimeException exception) {
                log.error("Không gửi được email cho {}: {}", reference, exception.getMessage(), exception);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    safeEmailAction.run();
                }
            });
        } else {
            safeEmailAction.run();
        }
    }

    private String greeting(String customerName) {
        return customerName == null || customerName.isBlank() ? "Quý khách" : customerName.trim();
    }

    private String bookingRoomDetailsTable(List<BookingRoomEmailDetail> bookingDetails) {
        StringBuilder table = new StringBuilder()
                .append("<div style=\"margin-top:20px;padding:16px;border:1px solid #e2e8f0;border-radius:10px;background:#f8fafc\">")
                .append("<div style=\"margin-bottom:10px;color:#334155;font-size:13px;font-weight:700\">Chi tiết đặt phòng</div>")
                .append("<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"width:100%;table-layout:fixed;border-collapse:collapse\">")
                .append("<thead><tr>")
                .append(bookingTableHeader("Số phòng", "16%"))
                .append(bookingTableHeader("Check-in", "27%"))
                .append(bookingTableHeader("Check-out", "27%"))
                .append(bookingTableHeader("Số đêm", "12%"))
                .append(bookingTableHeader("Tiền phòng", "18%"))
                .append("</tr></thead><tbody>");
        if (bookingDetails.isEmpty()) {
            table.append("<tr><td colspan=\"5\" style=\"padding:12px 4px;color:#64748b;font-size:12px\">Chưa có thông tin phòng</td></tr>");
        } else {
            for (BookingRoomEmailDetail detail : bookingDetails) {
                table.append("<tr>")
                        .append(bookingTableCell(valueOrDash(detail.roomNumber())))
                        .append(bookingTableCell(formatBookingDateTime(detail.checkIn())))
                        .append(bookingTableCell(formatBookingDateTime(detail.checkOut())))
                        .append(bookingTableCell(detail.nights() + " đêm"))
                        .append(bookingTableCell(formatAmount(detail.roomAmount())))
                        .append("</tr>");
            }
        }
        return table.append("</tbody></table></div>").toString();
    }

    private String bookingPriceSummaryTable(BookingPriceSummary summary) {
        StringBuilder rows = new StringBuilder()
                .append(detailRow("Tổng tiền phòng", formatAmount(summary.roomTotal()), false))
                .append(detailRow("Tổng tiền dịch vụ", formatAmount(summary.serviceTotal()), false));
        if (zeroIfNullAmount(summary.surchargeTotal()).signum() > 0) {
            rows.append(detailRow("Phụ thu", formatAmount(summary.surchargeTotal()), false));
        }
        rows.append(detailRow("Tạm tính", formatAmount(summary.subtotal()), false));
        if (zeroIfNullAmount(summary.roomDiscount()).signum() > 0) {
            rows.append(detailRow("Giảm tiền phòng", "-" + formatAmount(summary.roomDiscount()), false));
        }
        if (zeroIfNullAmount(summary.serviceDiscount()).signum() > 0) {
            rows.append(detailRow("Giảm tiền dịch vụ", "-" + formatAmount(summary.serviceDiscount()), false));
        }
        if (zeroIfNullAmount(summary.totalDiscount()).signum() > 0) {
            rows.append(detailRow("Giảm trực tiếp từ khuyến mãi", "-" + formatAmount(summary.totalDiscount()), false));
        }
        rows.append(detailRow("Tổng tiền được giảm", formatAmount(summary.totalSavings()), false))
                .append(detailRow("Tổng tiền cần thanh toán", formatAmount(summary.finalAmount()), true));
        return "<div style=\"margin-top:16px\">" + rows + "</div>";
    }

    private void appendBookingPriceSummaryPlain(StringBuilder plain, BookingPriceSummary summary) {
        plain.append("\nCHI TIẾT THANH TOÁN\n")
                .append("Tổng tiền phòng: ").append(formatAmount(summary.roomTotal())).append("\n")
                .append("Tổng tiền dịch vụ: ").append(formatAmount(summary.serviceTotal())).append("\n");
        if (zeroIfNullAmount(summary.surchargeTotal()).signum() > 0) {
            plain.append("Phụ thu: ").append(formatAmount(summary.surchargeTotal())).append("\n");
        }
        plain.append("Tạm tính: ").append(formatAmount(summary.subtotal())).append("\n");
        if (zeroIfNullAmount(summary.roomDiscount()).signum() > 0) {
            plain.append("Giảm tiền phòng: -").append(formatAmount(summary.roomDiscount())).append("\n");
        }
        if (zeroIfNullAmount(summary.serviceDiscount()).signum() > 0) {
            plain.append("Giảm tiền dịch vụ: -").append(formatAmount(summary.serviceDiscount())).append("\n");
        }
        if (zeroIfNullAmount(summary.totalDiscount()).signum() > 0) {
            plain.append("Giảm trực tiếp từ khuyến mãi: -").append(formatAmount(summary.totalDiscount())).append("\n");
        }
        plain.append("Tổng tiền được giảm: ").append(formatAmount(summary.totalSavings())).append("\n")
                .append("Tổng tiền cần thanh toán: ").append(formatAmount(summary.finalAmount())).append("\n");
    }

    private String bookingServicesTable(List<BookingRoomEmailDetail> bookingDetails) {
        List<BookingRoomEmailDetail> roomsWithServices = bookingDetails.stream()
                .filter(detail -> detail.services() != null && !detail.services().isEmpty())
                .toList();
        if (roomsWithServices.isEmpty()) {
            return "";
        }

        StringBuilder table = new StringBuilder()
                .append("<div style=\"margin-top:16px;padding:16px;border:1px solid #e2e8f0;border-radius:10px;background:#ffffff\">")
                .append("<div style=\"margin-bottom:10px;color:#334155;font-size:13px;font-weight:700\">Dịch vụ đã đặt</div>")
                .append("<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"width:100%;table-layout:fixed;border-collapse:collapse\">")
                .append("<thead><tr>")
                .append(bookingTableHeader("Phòng", "20%"))
                .append(bookingTableHeader("Dịch vụ", "38%"))
                .append(bookingTableHeader("SL", "12%"))
                .append(bookingTableHeader("Thành tiền", "30%"))
                .append("</tr></thead><tbody>");
        for (BookingRoomEmailDetail room : roomsWithServices) {
            for (BookingServiceEmailDetail service : room.services()) {
                BigDecimal lineTotal = serviceLineTotal(service);
                table.append("<tr>")
                        .append(bookingTableCell(valueOrDash(room.roomNumber())))
                        .append(bookingTableCell(valueOrDash(service.name())))
                        .append(bookingTableCell(String.valueOf(service.quantity())))
                        .append(bookingTableCell(formatAmount(lineTotal)))
                        .append("</tr>");
            }
        }
        return table.append("</tbody></table></div>").toString();
    }

    private String plainServices(List<BookingServiceEmailDetail> services) {
        if (services == null || services.isEmpty()) {
            return "";
        }
        return services.stream()
                .map(service -> "\n  - " + valueOrDash(service.name())
                        + " x" + service.quantity()
                        + " (" + formatAmount(serviceLineTotal(service)) + ")")
                .reduce("", String::concat);
    }

    private BigDecimal serviceLineTotal(BookingServiceEmailDetail service) {
        BigDecimal unitPrice = service.unitPrice() != null ? service.unitPrice() : BigDecimal.ZERO;
        return unitPrice.multiply(BigDecimal.valueOf(service.quantity()));
    }

    private static BigDecimal zeroIfNullAmount(BigDecimal amount) {
        return amount != null ? amount : BigDecimal.ZERO;
    }

    private String bookingTableHeader(String label, String width) {
        return "<th align=\"left\" width=\"" + width + "\" style=\"padding:8px 4px;border-bottom:1px solid #cbd5e1;color:#64748b;font-size:11px;font-weight:700\">"
                + escapeHtml(label) + "</th>";
    }

    private String bookingTableCell(String value) {
        return "<td style=\"padding:10px 4px;border-bottom:1px solid #e2e8f0;color:#334155;font-size:12px;line-height:1.5;vertical-align:top;word-break:break-word\">"
                + escapeHtml(value) + "</td>";
    }

    private String formatBookingDateTime(LocalDateTime value) {
        return value == null ? "—" : value.format(BOOKING_DATE_TIME_FORMAT);
    }

    private String valueOrDash(String value) {
        return value == null || value.isBlank() ? "—" : value.trim();
    }

    private String maskEmail(String email) {
        int atIndex = email == null ? -1 : email.indexOf('@');
        if (atIndex <= 0) {
            return "[email không hợp lệ]";
        }
        return email.charAt(0) + "***" + email.substring(atIndex);
    }

    private String formatAmount(BigDecimal amount) {
        return (amount != null ? amount : BigDecimal.ZERO).toPlainString() + " VND";
    }

    private String formatCheckoutAmount(BigDecimal amount) {
        NumberFormat formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"));
        formatter.setMinimumFractionDigits(0);
        formatter.setMaximumFractionDigits(2);
        return formatter.format(amount != null ? amount : BigDecimal.ZERO) + " ₫";
    }

    private void appendCheckoutInvoicePlain(StringBuilder plain, CheckoutInvoiceDetails invoice) {
        plain.append("HÓA ĐƠN THANH TOÁN\n");
        if (invoice.orderId() != null && !invoice.orderId().isBlank()) {
            plain.append("Mã hóa đơn: ").append(invoice.orderId()).append("\n");
        }
        plain.append("Ngày checkout: ").append(formatBookingDateTime(invoice.checkoutTime())).append("\n\n")
                .append("CHI TIẾT PHÒNG\n");
        for (CheckoutInvoiceRoomDetail room : invoice.rooms()) {
            plain.append("Phòng ").append(valueOrDash(room.roomNumber()));
            if (room.cancelled()) {
                plain.append(" (Đã hủy)");
            }
            plain.append(" | ").append(formatBookingDateTime(room.checkIn()))
                    .append(" - ").append(formatBookingDateTime(room.checkOut())).append("\n")
                    .append("  Tiền phòng: ").append(formatCheckoutAmount(room.roomAmount())).append("\n");
            if (room.services() != null) {
                for (CheckoutInvoiceServiceDetail service : room.services()) {
                    plain.append("  - ").append(valueOrDash(service.name()))
                            .append(" x").append(service.quantity())
                            .append(": ").append(formatCheckoutAmount(service.lineTotal())).append("\n");
                }
            }
            plain.append("  Phụ thu: ").append(formatCheckoutAmount(room.surchargeAmount())).append("\n")
                    .append("  Thành tiền phòng: ").append(formatCheckoutAmount(room.totalAmount())).append("\n");
        }
        plain.append("\nTỔNG KẾT THANH TOÁN\n")
                .append("Tiền phòng: ").append(formatCheckoutAmount(invoice.roomTotal())).append("\n")
                .append("Tiền dịch vụ: ").append(formatCheckoutAmount(invoice.serviceTotal())).append("\n")
                .append("Phụ thu: ").append(formatCheckoutAmount(invoice.surchargeTotal())).append("\n")
                .append("Giảm giá: -").append(formatCheckoutAmount(invoice.discountTotal())).append("\n")
                .append("Tổng hóa đơn: ").append(formatCheckoutAmount(invoice.totalAmount())).append("\n")
                .append("Đã thanh toán: ").append(formatCheckoutAmount(invoice.paidAmount())).append("\n")
                .append("Còn phải thanh toán: ").append(formatCheckoutAmount(invoice.remainingAmount())).append("\n");
        BigDecimal surplus = zeroIfNull(invoice.paidAmount()).subtract(zeroIfNull(invoice.totalAmount())).max(BigDecimal.ZERO);
        if (surplus.signum() > 0) {
            plain.append("Tiền thanh toán dư: ").append(formatCheckoutAmount(surplus)).append("\n")
                    .append("Khoản dư sẽ được xử lý hoàn theo phương thức đã xác nhận tại quầy.\n");
        }
    }

    private String checkoutInvoiceHtml(CheckoutInvoiceDetails invoice) {
        StringBuilder content = new StringBuilder()
                .append("<div style=\"margin-top:20px;padding:16px;border:1px solid #e2e8f0;border-radius:10px;background:#ffffff\">")
                .append("<div style=\"color:#0f172a;font-size:16px;font-weight:700\">Hóa đơn thanh toán</div>")
                .append("<div style=\"margin-top:5px;color:#64748b;font-size:12px;line-height:1.6\">");
        if (invoice.orderId() != null && !invoice.orderId().isBlank()) {
            content.append("Mã hóa đơn: ").append(escapeHtml(invoice.orderId())).append(" &nbsp;·&nbsp; ");
        }
        content.append("Ngày checkout: ").append(escapeHtml(formatBookingDateTime(invoice.checkoutTime())))
                .append("</div>")
                .append("<div style=\"margin-top:16px;color:#334155;font-size:13px;font-weight:700\">Chi tiết phòng</div>")
                .append("<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"width:100%;table-layout:fixed;border-collapse:collapse\">")
                .append("<thead><tr>")
                .append(invoiceTableHeader("Phòng / thời gian", "30%"))
                .append(invoiceTableHeader("Chi tiết dịch vụ", "28%"))
                .append(invoiceTableHeader("Tiền phòng", "14%"))
                .append(invoiceTableHeader("Phụ thu", "12%"))
                .append(invoiceTableHeader("Thành tiền", "16%"))
                .append("</tr></thead><tbody>");
        for (CheckoutInvoiceRoomDetail room : invoice.rooms()) {
            content.append("<tr><td style=\"padding:10px 4px;border-bottom:1px solid #e2e8f0;color:#334155;font-size:12px;line-height:1.6;vertical-align:top;word-break:break-word\"><strong>Phòng ")
                    .append(escapeHtml(valueOrDash(room.roomNumber()))).append("</strong>");
            if (room.cancelled()) {
                content.append("<br><span style=\"color:#b91c1c\">Đã hủy</span>");
            }
            content.append("<br>").append(escapeHtml(formatBookingDateTime(room.checkIn())))
                    .append("<br>").append(escapeHtml(formatBookingDateTime(room.checkOut())))
                    .append("</td><td style=\"padding:10px 4px;border-bottom:1px solid #e2e8f0;color:#475569;font-size:12px;line-height:1.6;vertical-align:top;word-break:break-word\">");
            if (room.services() == null || room.services().isEmpty()) {
                content.append("—");
            } else {
                for (int i = 0; i < room.services().size(); i++) {
                    CheckoutInvoiceServiceDetail service = room.services().get(i);
                    if (i > 0) content.append("<br>");
                    content.append(escapeHtml(valueOrDash(service.name())))
                            .append(" × ").append(service.quantity())
                            .append("<br>").append(escapeHtml(formatCheckoutAmount(service.lineTotal())));
                }
            }
            content.append("</td>")
                    .append(invoiceTableCell(formatCheckoutAmount(room.roomAmount())))
                    .append(invoiceTableCell(formatCheckoutAmount(room.surchargeAmount())))
                    .append(invoiceTableCell(formatCheckoutAmount(room.totalAmount()), true))
                    .append("</tr>");
        }
        content.append("</tbody></table></div>")
                .append("<div style=\"margin-top:16px;padding:16px;border:1px solid #bfdbfe;border-radius:10px;background:#eff6ff\">")
                .append("<div style=\"margin-bottom:8px;color:#1e3a8a;font-size:14px;font-weight:700\">Tổng kết thanh toán</div>")
                .append(invoiceSummaryRow("Tiền phòng", formatCheckoutAmount(invoice.roomTotal()), false))
                .append(invoiceSummaryRow("Tiền dịch vụ", formatCheckoutAmount(invoice.serviceTotal()), false))
                .append(invoiceSummaryRow("Phụ thu", formatCheckoutAmount(invoice.surchargeTotal()), false))
                .append(invoiceSummaryRow("Giảm giá", "-" + formatCheckoutAmount(invoice.discountTotal()), false))
                .append(invoiceSummaryRow("Tổng hóa đơn", formatCheckoutAmount(invoice.totalAmount()), true))
                .append(invoiceSummaryRow("Đã thanh toán", formatCheckoutAmount(invoice.paidAmount()), false))
                .append(invoiceSummaryRow("Còn phải thanh toán", formatCheckoutAmount(invoice.remainingAmount()), true));
        BigDecimal surplus = zeroIfNull(invoice.paidAmount()).subtract(zeroIfNull(invoice.totalAmount())).max(BigDecimal.ZERO);
        if (surplus.signum() > 0) {
            content.append(invoiceSummaryRow("Tiền thanh toán dư", formatCheckoutAmount(surplus), true))
                    .append("<div style=\"margin-top:8px;color:#475569;font-size:12px;line-height:1.6\">Khoản dư sẽ được xử lý hoàn theo phương thức đã xác nhận tại quầy.</div>");
        }
        return content.append("</div>").toString();
    }

    private String invoiceTableHeader(String label, String width) {
        return "<th align=\"left\" width=\"" + width + "\" style=\"padding:8px 4px;border-bottom:1px solid #cbd5e1;color:#64748b;font-size:10px;font-weight:700\">"
                + escapeHtml(label) + "</th>";
    }

    private String invoiceTableCell(String value) {
        return invoiceTableCell(value, false);
    }

    private String invoiceTableCell(String value, boolean emphasized) {
        return "<td align=\"right\" style=\"padding:10px 4px;border-bottom:1px solid #e2e8f0;color:"
                + (emphasized ? "#1d4ed8" : "#334155") + ";font-size:11px;font-weight:"
                + (emphasized ? "700" : "500") + ";vertical-align:top;word-break:break-word\">"
                + escapeHtml(value) + "</td>";
    }

    private String invoiceSummaryRow(String label, String value, boolean emphasized) {
        return "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"border-bottom:1px solid #dbeafe\"><tr>"
                + "<td style=\"padding:7px 0;color:" + (emphasized ? "#1e3a8a" : "#475569")
                + ";font-size:12px;font-weight:" + (emphasized ? "700" : "400") + "\">" + escapeHtml(label) + "</td>"
                + "<td align=\"right\" style=\"padding:7px 0;color:" + (emphasized ? "#1d4ed8" : "#334155")
                + ";font-size:12px;font-weight:" + (emphasized ? "700" : "500") + "\">" + escapeHtml(value) + "</td></tr></table>";
    }

    private BigDecimal zeroIfNull(BigDecimal amount) {
        return amount == null ? BigDecimal.ZERO : amount;
    }

    public record ShiftEmailEntry(
            LocalDate workDate,
            String shiftType,
            String shiftTime,
            String role,
            String note
    ) {}

    @Async
    public void sendWeeklyShiftScheduleEmail(
            String email,
            String employeeName,
            String hotelName,
            LocalDate weekStart,
            LocalDate weekEnd,
            List<ShiftEmailEntry> shifts) {
        if (email == null || email.isBlank()) {
            return;
        }
        try {
            DateTimeFormatter shortDate = DateTimeFormatter.ofPattern("dd/MM");
            DateTimeFormatter fullDate = DateTimeFormatter.ofPattern("dd/MM/yyyy");
            String weekLabel = weekStart.format(shortDate) + " - " + weekEnd.format(fullDate);
            String safeEmployee = (employeeName == null || employeeName.isBlank()) ? "Nhân viên" : employeeName.trim();
            String branch = (hotelName == null || hotelName.isBlank()) ? "Sen Việt" : hotelName.trim();
            List<ShiftEmailEntry> safeShifts = shifts == null ? List.of() : shifts;
            Map<LocalDate, ShiftEmailEntry> byDate = safeShifts.stream()
                    .filter(item -> item != null && item.workDate() != null)
                    .collect(Collectors.toMap(
                            ShiftEmailEntry::workDate,
                            Function.identity(),
                            (first, second) -> first
                    ));

            StringBuilder rows = new StringBuilder();
            StringBuilder plain = new StringBuilder();
            plain.append("Xin chào ").append(safeEmployee).append(",\n")
                    .append("Lịch ca làm việc tuần ").append(weekLabel)
                    .append(" tại ").append(branch)
                    .append(" (Tổng ").append(safeShifts.size()).append(" ca):\n\n");

            for (LocalDate day = weekStart; !day.isAfter(weekEnd); day = day.plusDays(1)) {
                String dayName = vietnameseDayName(day.getDayOfWeek());
                String dateText = day.format(shortDate);
                ShiftEmailEntry entry = byDate.get(day);
                boolean hasShift = entry != null;

                String rowBg = hasShift ? "#ffffff" : "#f8fafc";
                String badgeStyle;
                String badgeText;
                String detailHtml;

                if (hasShift) {
                    badgeStyle = shiftBadgeStyle(entry.shiftType());
                    badgeText = entry.shiftType() == null || entry.shiftType().isBlank() ? "Ca làm" : entry.shiftType();
                    String timeText = (entry.shiftTime() == null || entry.shiftTime().isBlank()) ? "" : entry.shiftTime();
                    String roleText = (entry.role() == null || entry.role().isBlank()) ? "" : entry.role();
                    String noteText = (entry.note() == null || entry.note().isBlank()) ? "" : entry.note().trim();

                    StringBuilder detail = new StringBuilder();
                    if (!timeText.isBlank()) {
                        detail.append("<div style=\"font-weight:700;color:#0f172a;font-size:13px\">")
                                .append(escapeHtml(timeText)).append("</div>");
                    }
                    if (!roleText.isBlank()) {
                        detail.append("<div style=\"margin-top:2px;color:#475569;font-size:12px\">Vị trí: <strong>")
                                .append(escapeHtml(roleText)).append("</strong></div>");
                    }
                    if (!noteText.isBlank()) {
                        detail.append("<div style=\"margin-top:3px;color:#64748b;font-size:11px;font-style:italic\">Ghi chú: ")
                                .append(escapeHtml(noteText)).append("</div>");
                    }
                    detailHtml = detail.toString();

                    plain.append("- ").append(dayName).append(" (").append(dateText).append("): ")
                            .append(badgeText)
                            .append(timeText.isBlank() ? "" : " (" + timeText + ")")
                            .append(roleText.isBlank() ? "" : " - " + roleText)
                            .append("\n");
                } else {
                    badgeStyle = "background:#f1f5f9;color:#64748b;border:1px solid #e2e8f0;";
                    badgeText = "Nghỉ";
                    detailHtml = "<span style=\"color:#94a3b8;font-size:12px\">Không có ca phân công</span>";
                    plain.append("- ").append(dayName).append(" (").append(dateText).append("): Nghỉ\n");
                }

                rows.append("<tr style=\"background:").append(rowBg).append("\">")
                        .append("<td style=\"padding:11px 12px;border-bottom:1px solid #e2e8f0;vertical-align:middle;white-space:nowrap\">")
                        .append("<div style=\"font-weight:700;color:#0f172a;font-size:13px\">").append(escapeHtml(dayName)).append("</div>")
                        .append("<div style=\"color:#64748b;font-size:12px;margin-top:2px\">").append(escapeHtml(dateText)).append("</div>")
                        .append("</td>")
                        .append("<td style=\"padding:11px 10px;border-bottom:1px solid #e2e8f0;vertical-align:middle;white-space:nowrap\">")
                        .append("<span style=\"display:inline-block;padding:4px 10px;border-radius:999px;font-size:12px;font-weight:700;")
                        .append(badgeStyle).append("\">").append(escapeHtml(badgeText)).append("</span>")
                        .append("</td>")
                        .append("<td style=\"padding:11px 12px;border-bottom:1px solid #e2e8f0;vertical-align:middle\">")
                        .append(detailHtml)
                        .append("</td>")
                        .append("</tr>");
            }

            String summaryCard = "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" "
                    + "style=\"background:#f8fafc;border:1px solid #e2e8f0;border-radius:12px;margin-bottom:20px\">"
                    + "<tr><td style=\"padding:14px 18px\">"
                    + invoiceSummaryRow("Nhân viên", safeEmployee, false)
                    + invoiceSummaryRow("Chi nhánh", branch, false)
                    + invoiceSummaryRow("Tuần làm việc", weekLabel, false)
                    + invoiceSummaryRow("Tổng số ca", safeShifts.size() + " ca", true)
                    + "</td></tr></table>";

            String scheduleTable = "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" "
                    + "style=\"border:1px solid #e2e8f0;border-radius:12px;overflow:hidden;border-collapse:separate\">"
                    + "<thead><tr style=\"background:#1e3a8a;color:#ffffff\">"
                    + "<th align=\"left\" style=\"padding:10px 12px;font-size:11px;text-transform:uppercase;letter-spacing:0.6px\">Ngày</th>"
                    + "<th align=\"left\" style=\"padding:10px 10px;font-size:11px;text-transform:uppercase;letter-spacing:0.6px\">Ca làm</th>"
                    + "<th align=\"left\" style=\"padding:10px 12px;font-size:11px;text-transform:uppercase;letter-spacing:0.6px\">Thời gian &amp; Vị trí</th>"
                    + "</tr></thead><tbody>"
                    + rows
                    + "</tbody></table>";

            String content = paragraph("Xin chào " + safeEmployee + ", Quản lý chi nhánh vừa cập nhật lịch phân ca làm việc của bạn. Vui lòng xem chi tiết bên dưới:")
                    + summaryCard
                    + scheduleTable
                    + "<div style=\"margin-top:18px;padding:12px 14px;border-radius:10px;background:#eff6ff;color:#1e40af;font-size:12px;line-height:1.6\">"
                    + "Vui lòng có mặt trước giờ vào ca <strong>10–15 phút</strong> để bàn giao công việc. Nếu cần đổi ca, hãy liên hệ Quản lý chi nhánh."
                    + "</div>";

            sendBrandedEmail(
                    email,
                    "Lịch ca làm việc tuần " + weekLabel + " - " + branch,
                    "LỊCH PHÂN CA LÀM VIỆC",
                    "Lịch ca làm tuần " + weekLabel,
                    plain.toString(),
                    branch,
                    content
            );
        } catch (Exception exception) {
            log.error("Không thể gửi email lịch ca làm tới {}", email, exception);
        }
    }

    private String vietnameseDayName(DayOfWeek dayOfWeek) {
        return switch (dayOfWeek) {
            case MONDAY -> "Thứ 2";
            case TUESDAY -> "Thứ 3";
            case WEDNESDAY -> "Thứ 4";
            case THURSDAY -> "Thứ 5";
            case FRIDAY -> "Thứ 6";
            case SATURDAY -> "Thứ 7";
            case SUNDAY -> "Chủ nhật";
        };
    }

    private String shiftBadgeStyle(String shiftType) {
        if (shiftType == null) {
            return "background:#f1f5f9;color:#475569;border:1px solid #cbd5e1;";
        }
        String normalized = shiftType.trim().toLowerCase();
        if (normalized.contains("sáng")) {
            return "background:#fef3c7;color:#92400e;border:1px solid #fde68a;";
        }
        if (normalized.contains("chiều")) {
            return "background:#dbeafe;color:#1e40af;border:1px solid #bfdbfe;";
        }
        if (normalized.contains("đêm") || normalized.contains("tối")) {
            return "background:#ede9fe;color:#5b21b6;border:1px solid #ddd6fe;";
        }
        return "background:#ecfeff;color:#155e75;border:1px solid #a5f3fc;";
    }

    private void sendBrandedEmail(
            String email,
            String subject,
            String eyebrow,
            String title,
            String plainText,
            String hotelName,
            String content) {
        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setTo(email);
            helper.setSubject(subject);
            helper.setText(plainText, emailTemplate(hotelName, subject, eyebrow, title, content));
            mailSender.send(message);
        } catch (MessagingException exception) {
            throw new IllegalStateException("Không thể tạo email HTML: " + subject, exception);
        }
    }

    private String emailTemplate(String hotelName, String preheader, String eyebrow, String title, String content) {
        String brand = hotelName == null || hotelName.isBlank() ? "Sen Việt" : hotelName.trim();
        return "<!doctype html><html lang=\"vi\"><head><meta charset=\"UTF-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
                + "<title>" + escapeHtml(preheader) + "</title></head>"
                + "<body style=\"margin:0;padding:0;background:#f1f5f9;font-family:Arial,Helvetica,sans-serif;color:#0f172a\">"
                + "<div style=\"display:none;max-height:0;overflow:hidden;opacity:0\">" + escapeHtml(preheader) + "</div>"
                + "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"background:#f1f5f9;padding:28px 12px\"><tr><td align=\"center\">"
                + "<table role=\"presentation\" width=\"600\" cellspacing=\"0\" cellpadding=\"0\" style=\"width:100%;max-width:600px;background:#ffffff;border-radius:16px;overflow:hidden\">"
                + "<tr><td style=\"padding:24px 30px;background:#172554;color:#ffffff\"><div style=\"font-size:12px;letter-spacing:1.5px;text-transform:uppercase;color:#bfdbfe\">"
                + escapeHtml(eyebrow) + "</div><div style=\"margin-top:7px;font-size:20px;font-weight:700\">" + escapeHtml(brand) + "</div></td></tr>"
                + "<tr><td style=\"padding:30px\">"
                + "<h1 style=\"margin:0 0 22px;color:#0f172a;font-size:22px;line-height:1.35\">" + escapeHtml(title) + "</h1>"
                + content
                + "<div style=\"margin-top:28px;padding-top:18px;border-top:1px solid #e2e8f0;color:#64748b;font-size:13px;line-height:1.6\">"
                + "Trân trọng,<br><strong style=\"color:#334155\">" + escapeHtml(brand) + "</strong></div>"
                + "</td></tr><tr><td style=\"padding:16px 30px;background:#f8fafc;color:#94a3b8;font-size:11px;line-height:1.5;text-align:center\">"
                + "Email được gửi tự động, vui lòng không trả lời trực tiếp thư này.</td></tr></table>"
                + "</td></tr></table></body></html>";
    }

    private String paragraph(String text) {
        return "<p style=\"margin:0 0 20px;color:#475569;font-size:14px;line-height:1.7\">" + escapeHtml(text) + "</p>";
    }

    private String detailRow(String label, String value, boolean emphasized) {
        String color = emphasized ? "#1d4ed8" : "#334155";
        String weight = emphasized ? "700" : "500";
        return "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"border-bottom:1px solid #e2e8f0\"><tr>"
                + "<td style=\"padding:12px 0;color:#64748b;font-size:13px\">" + escapeHtml(label) + "</td>"
                + "<td align=\"right\" style=\"padding:12px 0;color:" + color + ";font-size:13px;font-weight:" + weight + "\">"
                + escapeHtml(value) + "</td></tr></table>";
    }

    private String section(String heading, String content) {
        return "<div style=\"margin-top:20px;padding:16px;border:1px solid #e2e8f0;border-radius:10px;background:#f8fafc\">"
                + "<div style=\"margin-bottom:10px;color:#334155;font-size:13px;font-weight:700\">" + escapeHtml(heading) + "</div>"
                + "<div style=\"color:#475569;font-size:13px;line-height:1.8\">" + content + "</div></div>";
    }

    private String notice(String heading, String message, String background, String color) {
        return "<div style=\"margin-top:20px;padding:15px 16px;border-radius:10px;background:" + background + ";color:" + color + "\">"
                + "<div style=\"font-size:13px;font-weight:700\">" + escapeHtml(heading) + "</div>"
                + "<div style=\"margin-top:5px;font-size:13px;line-height:1.6\">" + escapeHtml(message) + "</div></div>";
    }

    private String htmlLines(String text) {
        return escapeHtml(text).replace("\r\n", "<br>").replace("\n", "<br>");
    }

    private String escapeHtml(String value) {
        if (value == null) {
            return "—";
        }
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
