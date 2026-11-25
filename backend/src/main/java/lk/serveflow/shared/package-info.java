/**
 * Cross-cutting infrastructure only: security, web error handling, common types. No business logic.
 *
 * <p>Usable by every module ({@code config}, {@code persistence}, {@code web}, {@code exception}).
 * Never imports from a module.
 */
@org.springframework.modulith.ApplicationModule(type = org.springframework.modulith.ApplicationModule.Type.OPEN)
package lk.serveflow.shared;
