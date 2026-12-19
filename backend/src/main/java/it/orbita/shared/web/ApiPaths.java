package it.orbita.shared.web;

/** Prefissi delle API REST. Le API sono versionate nel path. */
public final class ApiPaths {

    public static final String API_V1 = "/api/v1";
    public static final String PLATFORM = API_V1 + "/platform";
    public static final String AGENDA = API_V1 + "/agenda";
    public static final String AUTH = API_V1 + "/auth";

    private ApiPaths() {}
}
