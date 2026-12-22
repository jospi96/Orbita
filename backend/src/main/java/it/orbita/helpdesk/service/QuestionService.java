package it.orbita.helpdesk.service;

import org.jspecify.annotations.Nullable;

import it.orbita.helpdesk.dto.CustomerSupportResponse;
import it.orbita.helpdesk.dto.QuestionRequest;
import it.orbita.helpdesk.dto.QuestionResponse;
import it.orbita.helpdesk.dto.QuestionsInfoResponse;

/** Domande dalla home, una chat che non chiede un account: chi ha il segreto del link legge e risponde. */
public interface QuestionService {

    QuestionResponse open(@Nullable String session, QuestionRequest request, String clientIp);

    CustomerSupportResponse get(String token);

    CustomerSupportResponse write(String token, String message);

    /** Il cliente preferisce una persona all'assistente automatico. */
    CustomerSupportResponse askForOperator(String token);

    QuestionsInfoResponse info();
}
