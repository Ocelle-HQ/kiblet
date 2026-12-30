// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.Refused;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.MethodParameter;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Gives an address who asks, as a parameter: {@link OwnerDesk} or {@link Asker.Owner} at the owner's door,
 * {@link ProjectDesk} or {@link Asker.Agent} at the agents' door. For the other kind of visitor it is the refusal.
 */
final class Desks implements HandlerMethodArgumentResolver {

    private final Kiblet kiblet;
    private final ObjectProvider<DoorAgain> door;

    /** @param door only when it is needed, because the door is built with this */
    Desks(Kiblet kiblet, ObjectProvider<DoorAgain> door) {
        this.kiblet = kiblet;
        this.door = door;
    }

    /** Asks for the project only when the key belongs to the one in the address. */
    boolean isOpenTo(Authentication visitor, String projectInAddress) {
        return visitor != null && visitor.getPrincipal() instanceof Asker.Agent agent
                && agent.key().project().value().equals(projectInAddress)
                && Askers.fromStore(() -> exists(agent));
    }

    private boolean exists(Asker.Agent agent) {
        try {
            desk(agent).project();
            return true;
        } catch (Refused e) {
            return false;
        }
    }

    private ProjectDesk desk(Asker.Agent agent) {
        return kiblet.forProject(agent.key().project(), agent.identity());
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        var type = parameter.getParameterType();
        return type == OwnerDesk.class || type == ProjectDesk.class || Asker.class.isAssignableFrom(type);
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer container, NativeWebRequest request,
            WebDataBinderFactory binders) {
        var type = parameter.getParameterType();
        var visitor = SecurityContextHolder.getContext().getAuthentication();
        var asker = visitor == null ? null : visitor.getPrincipal();
        if (type.isInstance(asker)) {
            return asker;
        }
        if (type == OwnerDesk.class && asker instanceof Asker.Owner owner) {
            return kiblet.forOwner(owner.identity(), () -> door.getObject().ask());
        }
        if (type == ProjectDesk.class && asker instanceof Asker.Agent agent) {
            return desk(agent);
        }
        throw new AccessDeniedException("this address is not for this visitor");
    }
}
