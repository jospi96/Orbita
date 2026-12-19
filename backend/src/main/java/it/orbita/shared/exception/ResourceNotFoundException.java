package it.orbita.shared.exception;

/** Risorsa inesistente o non visibile nel tenant corrente. */
public class ResourceNotFoundException extends OrbitaException {

    private static final long serialVersionUID = 1L;

    private final String resource;
    private final transient Object identifier;

    public ResourceNotFoundException(String resource, Object identifier) {
        super(CommonErrorCode.RESOURCE_NOT_FOUND, resource + " non trovato: " + identifier);
        this.resource = resource;
        this.identifier = identifier;
    }

    public String getResource() {
        return resource;
    }

    public Object getIdentifier() {
        return identifier;
    }
}
