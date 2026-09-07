package server.concurrent;

import java.util.List;

@FunctionalInterface
public interface PostCommitDispatcher<O> {
    DispatchReport dispatch(List<O> outboundMessages);
}
