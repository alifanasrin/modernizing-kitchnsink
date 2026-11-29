package kitchen.sink.demo.service;

/** Gives a newly registered member the default role. */
public interface DefaultRoleAssigner {

    void assignTo(String memberId);
}
