package iuh.fit.se.hotelmanagement_be.modular.room.services.impl;

import com.corundumstudio.socketio.SocketIOServer;
import iuh.fit.se.hotelmanagement_be.exception.AppException;
import iuh.fit.se.hotelmanagement_be.exception.ErrorCode;
import iuh.fit.se.hotelmanagement_be.modular.room.entities.Amenity;
import iuh.fit.se.hotelmanagement_be.modular.room.repositories.AmenityRepository;
import iuh.fit.se.hotelmanagement_be.modular.room.repositories.RoomRepository;
import iuh.fit.se.hotelmanagement_be.modular.room.requests.AmenityRequest;
import iuh.fit.se.hotelmanagement_be.modular.room.responses.AmenityGetAllResponse;
import iuh.fit.se.hotelmanagement_be.modular.room.services.AmenityService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.text.Normalizer;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AmenityServiceImpl implements AmenityService {
    AmenityRepository amenityRepository;
    RoomRepository roomRepository;
    SocketIOServer socketIOServer;

    @Override
    public List<AmenityGetAllResponse> getAllAmenities() {
        List<Amenity> amenities = amenityRepository.findAll();
        Set<Long> usedAmenityIds = new HashSet<>(roomRepository.findUsedAmenityIds());

        return amenities.stream()
                .map(amenity -> toResponse(amenity, usedAmenityIds.contains(amenity.getId())))
                .toList();
    }

    @Override
    public AmenityGetAllResponse createAmenity(AmenityRequest request) {
        validateUniqueName(request.getName(), null);
        Amenity amenity = Amenity.builder()
                .name(request.getName().trim())
                .price(request.getPrice())
                .build();
        return toResponse(amenityRepository.save(amenity));
    }

    @Override
    public AmenityGetAllResponse updateAmenity(Long id, AmenityRequest request) {
        Amenity amenity = amenityRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tiện ích."));
        validateUniqueName(request.getName(), id);
        amenity.setName(request.getName().trim());
        amenity.setPrice(request.getPrice());
        Amenity saved = amenityRepository.save(amenity);
        publishAmenityUpdate(saved);
        return toResponse(saved, roomRepository.existsByAmenities_Id(id));
    }

    @Override
    @Transactional
    public void deleteAmenity(Long id) {
        Amenity amenity = amenityRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy tiện ích."));
        if (roomRepository.existsByAmenities_Id(id)) {
            throw new AppException(ErrorCode.AMENITY_IN_USE);
        }
        amenityRepository.delete(amenity);
        publishAmenityUpdate(amenity);
    }

    private void publishAmenityUpdate(Amenity amenity) {
        try {
            socketIOServer.getBroadcastOperations().sendEvent("amenity_catalog_updated");
        } catch (RuntimeException exception) {
            log.error("Could not publish amenity catalog update for amenity {}", amenity.getId(), exception);
        }
    }

    private void validateUniqueName(String name, Long excludedId) {
        boolean duplicate = amenityRepository.findAll().stream()
                .anyMatch(existing -> !existing.getId().equals(excludedId)
                        && existing.getName() != null
                        && normalizeName(existing.getName()).equals(normalizeName(name)));
        if (duplicate) {
            throw new IllegalArgumentException("Tên tiện ích đã tồn tại.");
        }
    }

    private AmenityGetAllResponse toResponse(Amenity amenity) {
        return toResponse(amenity, false);
    }

    private AmenityGetAllResponse toResponse(Amenity amenity, boolean inUse) {
        return AmenityGetAllResponse.builder()
                .id(amenity.getId())
                .name(amenity.getName())
                .price(amenity.getPrice())
                .inUse(inUse)
                .build();
    }

    private String normalizeName(String name) {
        return Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }
}
