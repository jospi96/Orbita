package it.orbita.consulting.service;

import it.orbita.consulting.dto.HoursAnswerRequest;
import it.orbita.consulting.dto.PublicHoursResponse;

/** Ore da confermare aperte dal link segreto. */
public interface PublicHoursService {

    PublicHoursResponse get(String token);

    PublicHoursResponse answer(String token, HoursAnswerRequest request);
}
