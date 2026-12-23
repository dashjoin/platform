package org.dashjoin.sdk;

import org.dashjoin.service.ExMapper;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/**
 * returns the message of an exception to the platform. The interface must be repeated here: apps
 * built with the SDK do not index dashjoin-core, so Quarkus does not see that the parent class is an
 * ExceptionMapper and would ignore this provider ("Error id ..." instead of the message)
 */
@Provider
public class SDKExMapper extends ExMapper implements ExceptionMapper<Throwable> {

}
