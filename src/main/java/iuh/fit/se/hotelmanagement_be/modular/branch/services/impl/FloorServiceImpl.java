package iuh.fit.se.hotelmanagement_be.modular.branch.services.impl;

import iuh.fit.se.hotelmanagement_be.exception.AppException;
import iuh.fit.se.hotelmanagement_be.exception.ErrorCode;
import iuh.fit.se.hotelmanagement_be.modular.branch.entities.Building;
import iuh.fit.se.hotelmanagement_be.modular.branch.entities.Floor;
import iuh.fit.se.hotelmanagement_be.modular.branch.repositories.BuildingRepository;
import iuh.fit.se.hotelmanagement_be.modular.branch.repositories.FloorRepository;
import iuh.fit.se.hotelmanagement_be.modular.branch.requests.FloorCreateRequest;
import iuh.fit.se.hotelmanagement_be.modular.branch.requests.FloorUpdateRequest;
import iuh.fit.se.hotelmanagement_be.modular.branch.responses.BuildingResponse;
import iuh.fit.se.hotelmanagement_be.modular.branch.responses.FloorResponse;
import iuh.fit.se.hotelmanagement_be.modular.branch.services.FloorService;
import iuh.fit.se.hotelmanagement_be.modular.room.repositories.RoomRepository;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class FloorServiceImpl implements FloorService {
    FloorRepository floorRepository;
    BuildingRepository buildingRepository;
    RoomRepository roomRepository;
    BuildingFloorSocketEmitter buildingFloorSocketEmitter;

    @Override
    public List<FloorResponse> getFloorsByBuildingId(String buildingId) {
        return floorRepository.findByBuildingId(buildingId).stream().map(f -> FloorResponse.builder()
                        .id(f.getId())
                        .floorNumber(f.getFloorNumber())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    public List<FloorResponse> getAllFloors(Long hotelId) {
        return floorRepository.findByBuilding_Hotel_Id(hotelId).stream().map(
                f -> FloorResponse.builder()
                        .id(f.getId())
                        .floorNumber(f.getFloorNumber())
                        .building(BuildingResponse.builder()
                                .id(f.getBuilding().getId())     // Lấy ID của building từ quan hệ f.getBuilding()
                                .name(f.getBuilding().getName()) // Lấy tên building
                                .build())
                        .build()
        ).collect(Collectors.toList());
    }

    @Override
    public FloorResponse createFloor(FloorCreateRequest request, Long hotelId) {
        if (hotelId == null) {
            throw new AppException(ErrorCode.MANAGER_HOTEL_NOT_ASSIGNED);
        }
        if (request == null || request.getBuildingId() == null || request.getBuildingId().isBlank()) {
            throw new AppException(ErrorCode.BUILDING_ID_REQUIRED);
        }
        if (request.getFloorNumber() == null) {
            throw new AppException(ErrorCode.FLOOR_NUMBER_REQUIRED);
        }

        Building building = buildingRepository.findByIdAndHotelId(request.getBuildingId(), hotelId)
                .orElseThrow(() -> new AppException(ErrorCode.BUILDING_NOT_FOUND));
        int floorNumber = request.getFloorNumber();
        String floorId = Floor.generateId(building.getId(), floorNumber);
        if (floorRepository.existsByBuilding_IdAndFloorNumber(building.getId(), floorNumber)
                || floorRepository.existsById(floorId)) {
            throw new AppException(ErrorCode.FLOOR_ALREADY_EXISTS);
        }

        Floor floor = floorRepository.save(Floor.builder()
                .building(building)
                .floorNumber(floorNumber)
                .build());


        FloorResponse floorResponse = FloorResponse.builder()
                .id(floor.getId())
                .floorNumber(floor.getFloorNumber())
                .building(BuildingResponse.builder()
                        .id(building.getId())
                        .name(building.getName())
                        .build())
                .build();

        buildingFloorSocketEmitter.emitFloorChanged(hotelId, "CREATE", floorResponse);
        return floorResponse;
    }


    @Override
    @Transactional
    public FloorResponse updateFloor(
            String floorId,
            FloorUpdateRequest request,
            Long hotelId,
            boolean isSuperAdmin
    ) {
        if (!isSuperAdmin && hotelId == null) {
            throw new AppException(ErrorCode.MANAGER_HOTEL_NOT_ASSIGNED);
        }

        if (request == null || request.getFloorNumber() == null) {
            throw new AppException(ErrorCode.FLOOR_NUMBER_REQUIRED);
        }

        Floor floor = isSuperAdmin
                ? floorRepository.findById(floorId)
                .orElseThrow(() -> new AppException(ErrorCode.FLOOR_NOT_FOUND))
                : floorRepository.findByIdAndBuilding_Hotel_Id(floorId, hotelId)
                .orElseThrow(() -> new AppException(ErrorCode.FLOOR_NOT_FOUND));

        int oldFloorNumber = floor.getFloorNumber();
        int newFloorNumber = request.getFloorNumber();

        if (floorRepository.existsByBuilding_IdAndFloorNumber(
                floor.getBuilding().getId(),
                newFloorNumber
        ) && oldFloorNumber != newFloorNumber) {
            throw new AppException(ErrorCode.FLOOR_NUMBER_ALREADY_EXISTS);
        }

        boolean changed = oldFloorNumber != newFloorNumber;

        if (changed) {
            floor.setFloorNumber(newFloorNumber);
            floor = floorRepository.save(floor);
        }

        Building building = floor.getBuilding();
        Long buildingHotelId = building.getHotel().getId();

        FloorResponse response = FloorResponse.builder()
                .id(floor.getId())
                .floorNumber(floor.getFloorNumber())
                .building(BuildingResponse.builder()
                        .id(building.getId())
                        .name(building.getName())
                        .build())
                .build();

        if (changed) {
            Map<String, Object> change = Map.of(
                    "label", "Số tầng",
                    "before", oldFloorNumber,
                    "after", floor.getFloorNumber()
            );

            Map<String, Object> eventData = Map.of(
                    "id", floor.getId(),
                    "floorNumber", floor.getFloorNumber(),
                    "building", Map.of(
                            "id", building.getId(),
                            "name", building.getName()
                    ),
                    "changes", List.of(change)
            );

            emitAfterCommit(() ->
                    buildingFloorSocketEmitter.emitFloorChanged(
                            buildingHotelId,
                            "UPDATED",
                            eventData,
                            isSuperAdmin
                    )
            );
        }

        return response;
    }

    @Override
    @Transactional
    public void deleteFloor(String floorId, Long hotelId, boolean isSuperAdmin) {
        if (!isSuperAdmin && hotelId == null) {
            throw new AppException(ErrorCode.MANAGER_HOTEL_NOT_ASSIGNED);
        }
        if (floorId == null || floorId.isBlank()) {
            throw new AppException(ErrorCode.FLOOR_NOT_FOUND);
        }

        Floor floor = isSuperAdmin
                ? floorRepository.findById(floorId)
                .orElseThrow(() -> new AppException(ErrorCode.FLOOR_NOT_FOUND))
                : floorRepository.findByIdAndBuilding_Hotel_Id(floorId, hotelId)
                .orElseThrow(() -> new AppException(ErrorCode.FLOOR_NOT_FOUND));

        if (roomRepository.existsByFloorId(floor.getId())) {
            throw new AppException(ErrorCode.FLOOR_HAS_ROOMS);
        }

        Building building = floor.getBuilding();
        Long buildingHotelId = building.getHotel().getId();
        Map<String, Object> eventData = Map.of(
                "id", floor.getId(),
                "floorNumber", floor.getFloorNumber(),
                "building", Map.of(
                        "id", building.getId(),
                        "name", building.getName()
                )
        );

        floorRepository.delete(floor);

        emitAfterCommit(() ->
                buildingFloorSocketEmitter.emitFloorChanged(
                        buildingHotelId,
                        "DELETED",
                        eventData,
                        isSuperAdmin
                )
        );
    }

    private void emitAfterCommit(Runnable emit) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            log.warn("Transaction synchronization is not active; floor socket event was not emitted");
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                emit.run();
            }
        });
    }
}
