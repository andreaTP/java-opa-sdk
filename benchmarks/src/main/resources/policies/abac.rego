package abac

default allow := false

default deny := false

allow if {
    some grant in data.grants
    grant.user == input.user
    grant.action == input.action
    grant.resource == input.resource
}

deny if {
    some entry in data.blacklist
    entry == input.user
}

decision := {"allow": allow, "deny": deny}
