package com.convention.web.rest.errors;

import java.net.URI;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;
import tech.jhipster.web.rest.errors.ProblemDetailWithCause;
import tech.jhipster.web.rest.errors.ProblemDetailWithCause.ProblemDetailWithCauseBuilder;

@SuppressWarnings("java:S110") // Inheritance tree of classes should not be too deep
public class BadRequestAlertException extends ErrorResponseException {

    private static final long serialVersionUID = 1L;

    private final String entityName;

    private final String errorKey;

    public BadRequestAlertException(String defaultMessage, String entityName, String errorKey) {
        this(ErrorConstants.DEFAULT_TYPE, defaultMessage, entityName, errorKey);
    }

    public BadRequestAlertException(URI type, String defaultMessage, String entityName, String errorKey) {
        this(type, defaultMessage, entityName, errorKey, entityName);
    }

    /**
     * Erreur métier traduisible : le client affiche la traduction de {@code error.<errorKey>}
     * dans la langue choisie, en y injectant {@code params} (ex. {"mois": "03/2026"}).
     */
    public BadRequestAlertException(String defaultMessage, String entityName, String errorKey, Map<String, ?> params) {
        this(ErrorConstants.DEFAULT_TYPE, defaultMessage, entityName, errorKey, params);
    }

    private BadRequestAlertException(URI type, String defaultMessage, String entityName, String errorKey, Object params) {
        super(
            HttpStatus.BAD_REQUEST,
            ProblemDetailWithCauseBuilder.instance()
                .withStatus(HttpStatus.BAD_REQUEST.value())
                .withType(type)
                .withTitle(defaultMessage)
                .withProperty("message", "error." + errorKey)
                .withProperty("params", params)
                .build(),
            null
        );
        this.entityName = entityName;
        this.errorKey = errorKey;
    }

    public String getEntityName() {
        return entityName;
    }

    public String getErrorKey() {
        return errorKey;
    }

    public ProblemDetailWithCause getProblemDetailWithCause() {
        return (ProblemDetailWithCause) this.getBody();
    }
}
