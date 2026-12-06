package iuh.fit.se.hotelmanagement_be.modular.promotion.services;

import iuh.fit.se.hotelmanagement_be.modular.auth.entities.Customer;
import iuh.fit.se.hotelmanagement_be.modular.promotion.requests.ClaimPromotionRequest;
import iuh.fit.se.hotelmanagement_be.modular.promotion.responses.CustomerPromotionResponse;
import iuh.fit.se.hotelmanagement_be.modular.promotion.responses.PromotionGetListByCustomerResponse;

import java.util.List;

public interface CustomerPromotionService {
    List<PromotionGetListByCustomerResponse> getPromotionsByCustomerId(String customerId);
    List<PromotionGetListByCustomerResponse> getMySavedPromotions();
    CustomerPromotionResponse claimPromotion(ClaimPromotionRequest request);
    void unsavePromotion(String promotionOrCustomerPromoId);
    void grantSignupWelcomePromotion(Customer customer);
}
