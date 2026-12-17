package iuh.fit.se.hotelmanagement_be.modular.branch.repositories;

import iuh.fit.se.hotelmanagement_be.modular.branch.entities.Hotel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface HotelRepository  extends JpaRepository<Hotel, Long> {
    boolean existsByName(String s);

    Optional<Hotel> findByName(String hotelName);
    List<Hotel> findAllByProvinceName(String provinceName);
    boolean existsByPhone(String phone);
    boolean existsByAddress(String address);
    boolean existsByNameAndIdNot(String name, Long id);
    boolean existsByPhoneAndIdNot(String phone, Long id);
    boolean existsByAddressAndIdNot(String address, Long id);

    @Query("select distinct hotel from Hotel hotel left join fetch hotel.roomPolicies")
    List<Hotel> findAllWithPublicDetails();
}
