-- Upgrades a database of Briventory from the schema 0.3.0 to the schema 0.4.0: the model of the inventory.
--
-- * a design is made by one or more molds, exactly one of them current (the others are alternative molds, kept for
--   the orders of parts); a source names each design (lot_name);
-- * a lot is exactly one of part, set, gear and minifigure (partition kind); a set is exactly one of official_set and
--   moc; a part is of a colour and a mold, and may be known by an element identifier of LEGO; the content of a set
--   (set_lots) and of a minifigure (minifigure_parts) is counted;
-- * the stock (lot_inventory) counts each lot, by condition and type of inventory, in each locker that holds it; who
--   may use it follows the container of the locker;
-- * a locker tells whether it mixes colours (color_mixed).
--
-- Every new table, every column of non-obvious meaning and every trigger is commented.
begin;

update configuration set database_revision = '0.4.0';

create domain domain_description as varchar(2048);

-- *********************************************************************************************************************
-- Lockers
-- *********************************************************************************************************************
alter table locker
    add column color_mixed boolean not null default false;

comment on column locker.color_mixed is 'true when the locker holds parts of several colours.';

-- *********************************************************************************************************************
-- Designs and molds
-- *********************************************************************************************************************
create table design (
    id bigserial constraint pk_design primary key
);

create table mold (
    id_design bigint not null
        constraint fk_mold_to_design references design(id) on update restrict on delete cascade,
    mold_id domain_name not null,
    alternative boolean not null,
    constraint pk_mold primary key (id_design, mold_id)
);

create unique index unique_mold_current_per_design on mold(id_design) where not alternative;

create table lot_name (
    id_color_source bigint not null
        constraint fk_lot_name_to_color_source references color_source(id) on update restrict on delete restrict,
    id_design bigint not null
        constraint fk_lot_name_to_design references design(id) on update restrict on delete cascade,
    name domain_name not null,
    constraint pk_lot_name primary key (id_color_source, id_design)
);

create function trgfunc_check_design_current_mold() returns trigger language plpgsql as
$$
/*
 * Checks that every design concerned by the row that fired the trigger has exactly one current mold (a mold that is
 * not an alternative): at most one is enforced by the partial index unique_mold_current_per_design, at least one by
 * this function. Called by deferred constraint triggers, on design (after insert) and on mold (after insert, update of
 * the design or of alternative, delete).
 *
 * A design that no longer exists is accepted: it was deleted, its molds with it (ON DELETE CASCADE).
 * The design is locked (FOR NO KEY UPDATE) before counting, so that two concurrent transactions changing its molds are
 * serialised.
 * A violation raises check_violation, with the name of the trigger as constraint.
 */
declare
    design_ids bigint[] := array[]::bigint[];
    design_id bigint;
begin
    if tg_table_name = 'design' then
        design_ids := array[new.id];
    else
        if tg_op in ('UPDATE', 'DELETE') then
            design_ids := design_ids || old.id_design;
        end if;
        if tg_op in ('INSERT', 'UPDATE') then
            design_ids := design_ids || new.id_design;
        end if;
    end if;

    foreach design_id in array design_ids loop
        perform from design where id = design_id for no key update;
        continue when not found; -- the design was deleted

        if not exists(select from mold where id_design = design_id and not alternative) then
            raise exception using
                errcode = 'check_violation',
                constraint = tg_name,
                message = format('%s: design id = %s has no current mold', tg_name, design_id);
        end if;
    end loop;

    return null; -- the result of an AFTER trigger is ignored
end;
$$;

comment on function trgfunc_check_design_current_mold() is
    'Checks that a design has a current mold (one not alternative), for deferred constraint triggers.';

create constraint trigger trg_design_current_mold
    after insert on design
    deferrable initially deferred
    for each row
execute function trgfunc_check_design_current_mold();

create constraint trigger trg_design_current_mold
    after insert or update of id_design, alternative or delete on mold
    deferrable initially deferred
    for each row
execute function trgfunc_check_design_current_mold();

-- *********************************************************************************************************************
-- Lots
-- *********************************************************************************************************************
create table lot (
    id bigserial constraint pk_lot primary key
);

create table part (
    id_lot bigint
        constraint pk_part primary key
        constraint fk_part_to_lot references lot(id) on update restrict on delete cascade,
    id_color bigint not null
        constraint fk_part_to_color references color(id) on update restrict on delete restrict,
    id_design bigint not null,
    mold_id domain_name not null,
    constraint fk_part_to_mold foreign key (id_design, mold_id) references mold(id_design, mold_id)
        on update cascade on delete restrict,
    constraint unique_part_on_color_and_mold unique (id_color, id_design, mold_id)
);

create table element (
    id_lot bigint
        constraint pk_element primary key
        constraint fk_element_to_part references part(id_lot) on update restrict on delete cascade,
    element_id integer not null
        constraint unique_element_element_id unique
        constraint check_element_element_id check (element_id > 0)
);

create table gear (
    id_lot bigint
        constraint pk_gear primary key
        constraint fk_gear_to_lot references lot(id) on update restrict on delete cascade
);

create table minifigure (
    id_lot bigint
        constraint pk_minifigure primary key
        constraint fk_minifigure_to_lot references lot(id) on update restrict on delete cascade
);

create table set (
    id_lot bigint
        constraint pk_set primary key
        constraint fk_set_to_lot references lot(id) on update restrict on delete cascade,
    name domain_name not null
);

create table official_set (
    id_lot bigint
        constraint pk_official_set primary key
        constraint fk_official_set_to_set references set(id_lot) on update restrict on delete cascade,
    number integer not null
        constraint check_official_set_number check (number > 0)
);

create table moc (
    id_lot bigint
        constraint pk_moc primary key
        constraint fk_moc_to_set references set(id_lot) on update restrict on delete cascade
);

create table set_lots (
    id_set bigint not null
        constraint fk_set_lots_to_set references set(id_lot) on update restrict on delete cascade,
    id_lot bigint not null
        constraint fk_set_lots_to_lot references lot(id) on update restrict on delete restrict,
    amount integer not null
        constraint check_set_lots_amount check (amount > 0),
    constraint pk_set_lots primary key (id_set, id_lot),
    constraint check_set_lots_not_itself check (id_set <> id_lot)
);

create table minifigure_parts (
    id_minifigure bigint not null
        constraint fk_minifigure_parts_to_minifigure references minifigure(id_lot) on update restrict on delete cascade,
    id_part bigint not null
        constraint fk_minifigure_parts_to_part references part(id_lot) on update restrict on delete restrict,
    amount integer not null
        constraint check_minifigure_parts_amount check (amount > 0),
    constraint pk_minifigure_parts primary key (id_minifigure, id_part)
);

/*
 * The partition {part, set, gear, minifigure} of lot: a lot is exactly one of them.
 */
create constraint trigger trg_inheritance_group_lot_kind
    after insert on lot
    deferrable initially deferred
    for each row
execute function trgfunc_check_inheritance_group(
    'partition', 'lot', 'id', 'part:id_lot', 'set:id_lot', 'gear:id_lot', 'minifigure:id_lot');

create constraint trigger trg_inheritance_group_lot_kind
    after insert or update of id_lot or delete on part
    deferrable initially deferred
    for each row
execute function trgfunc_check_inheritance_group(
    'partition', 'lot', 'id', 'part:id_lot', 'set:id_lot', 'gear:id_lot', 'minifigure:id_lot');

create constraint trigger trg_inheritance_group_lot_kind
    after insert or update of id_lot or delete on set
    deferrable initially deferred
    for each row
execute function trgfunc_check_inheritance_group(
    'partition', 'lot', 'id', 'part:id_lot', 'set:id_lot', 'gear:id_lot', 'minifigure:id_lot');

create constraint trigger trg_inheritance_group_lot_kind
    after insert or update of id_lot or delete on gear
    deferrable initially deferred
    for each row
execute function trgfunc_check_inheritance_group(
    'partition', 'lot', 'id', 'part:id_lot', 'set:id_lot', 'gear:id_lot', 'minifigure:id_lot');

create constraint trigger trg_inheritance_group_lot_kind
    after insert or update of id_lot or delete on minifigure
    deferrable initially deferred
    for each row
execute function trgfunc_check_inheritance_group(
    'partition', 'lot', 'id', 'part:id_lot', 'set:id_lot', 'gear:id_lot', 'minifigure:id_lot');

/*
 * The partition {official_set, moc} of set: a set is exactly one of them.
 */
create constraint trigger trg_inheritance_group_set_kind
    after insert on set
    deferrable initially deferred
    for each row
execute function trgfunc_check_inheritance_group(
    'partition', 'set', 'id_lot', 'official_set:id_lot', 'moc:id_lot');

create constraint trigger trg_inheritance_group_set_kind
    after insert or update of id_lot or delete on official_set
    deferrable initially deferred
    for each row
execute function trgfunc_check_inheritance_group(
    'partition', 'set', 'id_lot', 'official_set:id_lot', 'moc:id_lot');

create constraint trigger trg_inheritance_group_set_kind
    after insert or update of id_lot or delete on moc
    deferrable initially deferred
    for each row
execute function trgfunc_check_inheritance_group(
    'partition', 'set', 'id_lot', 'official_set:id_lot', 'moc:id_lot');

-- *********************************************************************************************************************
-- Stock
-- *********************************************************************************************************************
create table lot_condition (
    id bigserial constraint pk_lot_condition primary key,
    name domain_name not null constraint unique_lot_condition_name unique,
    new boolean not null,
    description domain_description
);

create table inventory_type (
    id bigserial constraint pk_inventory_type primary key,
    name domain_name not null constraint unique_inventory_type_name unique,
    description domain_description
);

create table sellable_lots (
    id_inventory_type bigint
        constraint pk_sellable_lots primary key
        constraint fk_sellable_lots_to_inventory_type references inventory_type(id)
            on update restrict on delete cascade,
    stock boolean not null
);

create table lot_inventory (
    id_locker bigint not null
        constraint fk_lot_inventory_to_locker references locker(id) on update restrict on delete restrict,
    id_lot bigint not null
        constraint fk_lot_inventory_to_lot references lot(id) on update restrict on delete restrict,
    id_lot_condition bigint not null
        constraint fk_lot_inventory_to_lot_condition references lot_condition(id) on update restrict on delete restrict,
    id_inventory_type bigint not null
        constraint fk_lot_inventory_to_inventory_type references inventory_type(id)
            on update restrict on delete restrict,
    amount integer not null
        constraint check_lot_inventory_amount check (amount > 0),
    constraint pk_lot_inventory primary key (id_locker, id_lot, id_lot_condition, id_inventory_type)
);

-- *********************************************************************************************************************
-- Comments
-- *********************************************************************************************************************
comment on table design is 'A design of item (a shape), made by one or more molds over time.';
comment on table mold is
    'Weak entity of design: a mold that made the design. Exactly one mold per design is current (alternative = false: unique_mold_current_per_design, trg_design_current_mold); the others are former molds, kept for the orders of parts.';
comment on column mold.mold_id is 'The number of the mold, as the manufacturer engraves it.';
comment on column mold.alternative is 'false for the current mold of the design, true for a former one.';
comment on table lot_name is 'The name a source gives to a design: one name per source and design.';
comment on table lot is
    'Something that can be stored and counted: abstract, exactly one of part, set, gear and minifigure (partition kind, trg_inheritance_group_lot_kind).';
comment on table part is 'Subtype of lot: a part, of a colour, made by a mold of a design; unique per colour and mold.';
comment on table element is 'Subtype of part: a part known by an element identifier of LEGO, unique.';
comment on column element.element_id is 'The element identifier of LEGO, unique.';
comment on table gear is 'Subtype of lot: a gear (clothes, bags, video games...).';
comment on table minifigure is 'Subtype of lot: a minifigure, made of parts (minifigure_parts).';
comment on table set is
    'Subtype of lot: a set, made of lots (set_lots). Abstract, exactly one of official_set and moc (partition kind, trg_inheritance_group_set_kind).';
comment on column set.name is 'The name of the set; for an official set, the number of its model at BrickLink (e.g. 31058-1).';
comment on table official_set is 'Subtype of set: a set sold by its manufacturer.';
comment on column official_set.number is
    'The number of the set at its manufacturer, not unique: the models of a 3-in-1 set share it (BrickLink numbers them -1, -2, -3).';
comment on table moc is 'Subtype of set: a set designed by a fan (My Own Creation).';
comment on table set_lots is 'The content of a set: the amount of each lot it holds.';
comment on table minifigure_parts is 'The content of a minifigure: the amount of each part it holds.';
comment on table lot_condition is 'A condition of the lots (new, used...).';
comment on table inventory_type is 'A type of inventory, telling what the lots are for.';
comment on table sellable_lots is 'Subtype of inventory_type: the lots of this type can be sold.';
comment on column sellable_lots.stock is 'true when the lots of this type are stock to sell.';
comment on table lot_inventory is
    'The stock: the amount of a lot, of a condition and a type of inventory, in a locker. A lot spread over several lockers has a row per locker; the total is their sum, never stored. Who may use it follows the container of the locker (shared or private).';
comment on trigger trg_design_current_mold on design is 'A design has a current mold: checked when it is created.';
comment on trigger trg_design_current_mold on mold is 'A design has a current mold: checked when a mold is added, changed or removed.';
comment on trigger trg_inheritance_group_lot_kind on lot is 'Partition kind of lot: a lot is exactly one of part, set, gear and minifigure.';
comment on trigger trg_inheritance_group_lot_kind on part is 'Partition kind of lot: a lot is exactly one of part, set, gear and minifigure.';
comment on trigger trg_inheritance_group_lot_kind on set is 'Partition kind of lot: a lot is exactly one of part, set, gear and minifigure.';
comment on trigger trg_inheritance_group_lot_kind on gear is 'Partition kind of lot: a lot is exactly one of part, set, gear and minifigure.';
comment on trigger trg_inheritance_group_lot_kind on minifigure is 'Partition kind of lot: a lot is exactly one of part, set, gear and minifigure.';
comment on trigger trg_inheritance_group_set_kind on set is 'Partition kind of set: a set is exactly one of official_set and moc.';
comment on trigger trg_inheritance_group_set_kind on official_set is 'Partition kind of set: a set is exactly one of official_set and moc.';
comment on trigger trg_inheritance_group_set_kind on moc is 'Partition kind of set: a set is exactly one of official_set and moc.';

commit;
