/*
 * Briventory database patch 0.1.0 -> 0.2.0 (MINOR: additive, no table changed).
 *
 * Enforces the inheritance group {private_container, shared_container} of container as a PARTITION: every container
 * is exactly one of private or shared. The check is a deferred constraint trigger, run at the commit of the
 * transaction, so that a container and its child are written in any order within one transaction.
 *
 * The check is the generic function trgfunc_check_inheritance_group, shared by every inheritance group of the schema
 * (AGENTS.md, section 7.5): each group is declared by the arguments of its triggers.
 */
BEGIN;

create function trgfunc_check_inheritance_group() returns trigger language plpgsql as
$$
/*
 * Checks that a parent row has the number of children its inheritance group allows. Called by deferred constraint
 * triggers, on the parent (after insert) and on every child of the group (after insert, update of the key, delete).
 *
 * Arguments of the trigger:
 *   0      the constraint: 'coverage' (1..n), 'disjunction' (0..1) or 'partition' (exactly 1);
 *   1      the parent table;
 *   2      the key column of the parent;
 *   3..n   the children of the group, as 'table:column', the column being the foreign key to the parent key.
 *
 * A parent row that no longer exists is accepted: it was deleted, its children with it (ON DELETE CASCADE).
 * The parent row is locked (FOR NO KEY UPDATE) before counting, so that two concurrent transactions adding a child to
 * the same parent are serialised: the second one counts the child committed by the first.
 * A violation raises check_violation, with the name of the trigger as constraint.
 */
declare
    group_constraint constant text := tg_argv[0];
    parent_table constant text := tg_argv[1];
    parent_key constant text := tg_argv[2];
    -- The keys of the parent rows to check: the parent row itself, or the old and new parents of a child row.
    parent_keys text[] := array[]::text[];
    parent_key_value text;
    child text;
    child_count integer;
    parent_exists boolean;
    has_child boolean;
    i integer;
begin
    if group_constraint not in ('coverage', 'disjunction', 'partition') then
        raise exception 'trgfunc_check_inheritance_group: unknown constraint %', group_constraint;
    end if;

    if tg_table_name = parent_table then
        parent_keys := array[to_jsonb(new) ->> parent_key];
    else
        -- The foreign key column of the child table that fired the trigger.
        for i in 3 .. tg_nargs - 1 loop
            if split_part(tg_argv[i], ':', 1) = tg_table_name then
                if tg_op in ('UPDATE', 'DELETE') then
                    parent_keys := parent_keys || (to_jsonb(old) ->> split_part(tg_argv[i], ':', 2));
                end if;
                if tg_op in ('INSERT', 'UPDATE') then
                    parent_keys := parent_keys || (to_jsonb(new) ->> split_part(tg_argv[i], ':', 2));
                end if;
            end if;
        end loop;
    end if;

    foreach parent_key_value in array parent_keys loop
        continue when parent_key_value is null;

        -- %L: the key is given as an untyped literal, coerced to the type of the column (indexes used).
        execute format('select true from %I where %I = %L for no key update',
                       parent_table, parent_key, parent_key_value)
            into parent_exists;
        continue when parent_exists is null; -- the parent was deleted

        child_count := 0;
        for i in 3 .. tg_nargs - 1 loop
            child := tg_argv[i];
            execute format('select exists(select from %I where %I = %L)',
                           split_part(child, ':', 1), split_part(child, ':', 2), parent_key_value)
                into has_child;
            if has_child then
                child_count := child_count + 1;
            end if;
        end loop;

        if (group_constraint = 'coverage' and child_count < 1)
            or (group_constraint = 'disjunction' and child_count > 1)
            or (group_constraint = 'partition' and child_count <> 1) then
            raise exception using
                errcode = 'check_violation',
                constraint = tg_name,
                message = format('%s: %s %s = %s has %s child(ren) in the group, %s violated',
                                 tg_name, parent_table, parent_key, parent_key_value, child_count, group_constraint);
        end if;
    end loop;

    return null; -- the result of an AFTER trigger is ignored
end;
$$;

comment on function trgfunc_check_inheritance_group() is
    'Generic check of an inheritance group (coverage, disjunction, partition), for deferred constraint triggers.';

/*
 * The existing data must already satisfy the partition: the triggers only check the rows written from now on.
 */
do
$$
declare
    violations bigint;
begin
    select count(*)
    from container c
    where (select count(*) from private_container p where p.id_container = c.id)
        + (select count(*) from shared_container s where s.id_container = c.id) <> 1
    into violations;

    if violations > 0 then
        raise exception 'Patch 0.1.0-0.2.0: % container(s) are neither private nor shared, or both: fix them first',
            violations;
    end if;
end;
$$;

/*
 * The partition {private_container, shared_container} of container: a container is exactly one of them.
 */
create constraint trigger trg_inheritance_group_container_kind
    after insert on container
    deferrable initially deferred
    for each row
execute function trgfunc_check_inheritance_group(
    'partition', 'container', 'id', 'private_container:id_container', 'shared_container:id_container');

create constraint trigger trg_inheritance_group_container_kind
    after insert or update of id_container or delete on private_container
    deferrable initially deferred
    for each row
execute function trgfunc_check_inheritance_group(
    'partition', 'container', 'id', 'private_container:id_container', 'shared_container:id_container');

create constraint trigger trg_inheritance_group_container_kind
    after insert or update of id_container or delete on shared_container
    deferrable initially deferred
    for each row
execute function trgfunc_check_inheritance_group(
    'partition', 'container', 'id', 'private_container:id_container', 'shared_container:id_container');

update configuration set database_revision = '0.2.0';

COMMIT;
