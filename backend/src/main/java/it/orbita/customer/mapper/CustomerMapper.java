package it.orbita.customer.mapper;

import org.mapstruct.Mapper;

import it.orbita.customer.dto.CustomerContact;
import it.orbita.customer.dto.CustomerResponse;
import it.orbita.customer.entity.Customer;

@Mapper
public interface CustomerMapper {

    CustomerResponse toResponse(Customer customer);

    CustomerContact toContact(Customer customer);
}
