# Stock and orders: feature design

> Format: see [Feature enhancements README](../../README.md)

**Status:** implemented (1.4.1)

Several adults take medicines for years. Each medicine runs out on its own day, so buying them interrupts more than once a week. Meds Tracker makes them all last
until the same day, so that **one order a month** is enough. The pages are in [ui-design.md](ui-design.md).

| In scope | Later | Not at all |
|---|---|---|
| Continuous medicines: tablets, capsules, syrups and sprays | Appointments | As-needed medicines and short courses: they are bought in full |
| Stock, forecast, the monthly order | Prescriptions, as files | Substitutes: a medicine is one exact product |
| Mails about orders | Reminders of other medical needs | Expiry dates: stock lasts less than 3 months |

## Identity

| Field | Value |
|---|---|
| ID, port, schema | `meds-tracker`, 9103, `aster_meds_tracker` |
| Launchpad | One tile, "Meds Tracker", in a new section "Health" |
| Access | Role `manager` for everything. Admins have it anyway, and nobody else is given it |

## Concepts

| Concept | Meaning |
|---|---|
| **Person** | Who takes medicines. Only a name: no login |
| **Medicine** | Brand name, form and pack, with notes |
| **Chemical** | An active substance such as metformin, with what it does and how it acts |
| **Composition** | The chemicals in a medicine, each with its strength |
| **Pack** | What is bought: a strip, bottle or unit, with a number of tablets, ml or puffs in it |
| **Regimen** | A person takes a medicine: how much, on which days, from when, and until when if that is known |
| **Stock** | One supply of a medicine for the household, also if two people take it |
| **Order** | Packs to buy: suggested, placed, received |

### Forms, packs and units

The form decides the unit. Doses, stock and pack size of a medicine are all in that unit, so the calculations are the same for every form.

| Form | Unit | Smallest step of a dose | Usual pack | Example |
|---|---|---|---|---|
| Tablet | tablet | 0.25 | Strip | Strip of 15 tablets |
| Capsule | capsule | 1 | Strip | Strip of 10 capsules |
| Syrup | ml | 0.5 | Bottle | Bottle of 200 ml |
| Spray | puff | 1 | Unit | Unit of 120 puffs |

- **The pack can be changed** for a medicine, such as tablets that come in a bottle.
- **Pack size is what can really be used.** If a spray needs some puffs before its first use, enter a little less than its label says.
- Form and pack size are asked for when a medicine is added. Once it has stock, a regimen or a composition, its form is fixed, since its numbers would change their meaning. A new
  pack size applies from then on: stock is kept in units, not in packs.
- **Chemicals and compositions are static data.** Nobody edits them on the pages, and changing a medicine leaves them as they are.
- **A medicine has no strength of its own.** The brand name tells it, and the composition has it for each chemical.
- Forms are a list in the code. Another one, such as drops, needs a line there and no change to the database.
- **A spray belongs to one person.** If two people use the same product, it is entered twice, with the person in its name. Otherwise one could run out while the
  total still looks fine. Syrups can be shared.

### Regimens

- **How much:** morning, afternoon, evening and night, each in the medicine's unit, such as 0.5 tablets, 10 ml or 2 puffs.
- **Which days:** every day, weekly on one or more weekdays, every so many days from the start date, or monthly on one day. A shorter month than that day has it
  on its last day.
- **A new dose is a new regimen.** The old one ends the day before, so what was taken in the past stays right.

## Stock

**Stock goes down by itself.** Nobody ticks off doses. It is calculated day by day from the last count, and never saved:

> stock = last count + received − removed − doses since then, and never below 0

| Entry | Effect |
|---|---|
| Count | Sets the stock. Replaces everything before it |
| Received | Adds, usually from an order |
| Returned, thrown away | Removes |
| Correction | Adds or removes, with a note |

- **A count is taken as before that day's doses.** If they were already taken, the forecast is one day too early at most, which is the safe side.
- Forgotten doses make the real stock higher than the calculated one. The count before each order puts it right.
- A wrong entry can be deleted, and the stock follows.

**Counting** is full packs, plus what is left of an open one:

| Form | The open pack |
|---|---|
| Tablet, capsule | Loose tablets or capsules, counted |
| Syrup | ml, estimated. Buttons for a quarter, a half and three quarters of the bottle |
| Spray | Puffs, if it has a counter. Otherwise it is left empty, and only full units are counted: Aster keeps its own number for the open one |

## The order

### Settings

| Setting | Default | Meaning |
|---|---|---|
| Order day | 1 | Day of the month, 1 to 28 |
| Delivery | 3 days | From the order to having the medicines |
| Margin | 7 days | For a late order or a wrong count |
| Notice | 7 days | How long before the order day, or before the last chance to buy, a mail comes |

### How much to buy

For each medicine, on the order day:

> needed = all doses from this order day until the next one + delivery + margin
>
> packs = ( needed − stock − already on its way ) ÷ pack size, rounded up or down, and never below 0

**All medicines aim at the same day:** the next order day + delivery + margin. Packs are rounded so that a medicine ends as close to it as possible:

- **Down**, if one pack less ends closer to that day. A pack isn't bought only to fill the margin.
- **Up**, if one pack less would end before the next order arrives, or if one more ends closer.

So the margin is what medicines aim at, and the delivery what they always reach. With large packs, some end only a day after it.

One tablet a day, in strips of 15:

| Order day | Stock | Days to cover | Needed | Missing | Buy | Stock after |
|---|---|---|---|---|---|---|
| 1 January | 12 | 31 + 10 | 41 | 29 | 2 strips | 42 |
| 1 February | 11 | 28 + 10 | 38 | 27 | 2 strips | 41 |
| 1 March | 13 | 31 + 10 | 41 | 28 | 2 strips | 43 |

On 1 January, for each form:

| Medicine | Dose a day | Stock | Needed for 41 days | Missing | Buy |
|---|---|---|---|---|---|
| Tablet, strip of 15 | 1 tablet | 12 | 41 | 29 | 2 strips |
| Syrup, bottle of 200 ml | 10 ml | 150 ml | 410 ml | 260 ml | 1 bottle: ends on 5 February, and 2 only on 25 February |
| Spray, unit of 120 puffs | 4 puffs | 60 puffs | 164 puffs | 104 puffs | 1 unit |

- The first order brings everything into line. There is no special case for it.
- What rounding up leaves over makes the next order smaller.
- A regimen that ends counts only until its last day, so nothing is bought for the time after it.
- An order that is placed late covers the same days, from the day it is placed. It can be placed until the notice for the next order day; then that one takes over.

### Cost

- **Price:** each medicine can have the price of one pack, in rupees. It is optional, and what has none is left out of every total.
- **Order:** packs × price, an estimate. Placing an order saves the prices with it, so that a new price doesn't rewrite old orders.
- **Discount:** 10% of the whole order, unless it is switched off. The choice is saved with the order. It isn't in the monthly need.
- **Monthly need:** what 30 days take with the doses of today, and its cost. It has nothing to do with stock or whole packs, so it shows what the medicines cost
  in the long run. Weekdays and intervals are averaged, and a monthly dose counts once. Doses that begin later aren't in it.

### States

| State | Meaning |
|---|---|
| Draft | Follows stock and doses, and is calculated each time. Only numbers of packs that were changed by hand are saved |
| Placed | Fixed. Counts as on its way |
| Received | Each medicine was confirmed with what really came, also nothing. The packs are now stock |
| Cancelled | Nothing comes. The next draft makes up for it |

### Running out early

A medicine that runs out **before the next monthly order can arrive** is bought early: enough to last until then, plus the margin. After that it is back in the
monthly order. This happens with a new medicine, a higher dose, or a count that finds less than expected.

## Mails

Sent through Aster's [mail service](../../../../../../gateway/docs/feature-enhancements/2026-12-26/mail-service/feature-design.md) by a job at 08:00.

| Mail | When | Content |
|---|---|---|
| **Order coming up** | Notice (7 days) before the order day | The draft, and a request to count first |
| **Order today** | On the order day, unless it is placed | The list |
| **Still not ordered** | 2 days after it | The list, with what runs out first |
| **Did it arrive?** | 2 days after the expected delivery, unless it is received | What was ordered |
| **Runs out early** | Notice and delivery before it runs out, and again on the last day to buy | Medicine, day, and packs to buy |

- The list has medicine, packs to buy ("2 bottles of 200 ml"), what is left and the day it runs out, as a table in HTML and as text to forward to a pharmacy.
- An order with nothing to buy sends no mail. What was never counted isn't reported as running out early.
- **Mails have no names of people**, since a mail leaves the house and the pharmacy's list doesn't need them.
- If the server was off at 08:00, the mail goes out at the next run, unless it no longer matters.
- Each is sent once. Its ID in the mail service, such as `order-today/2027-02-01`, makes sure of that.

## Not in use, and deleting

**Not in use** lists medicines that have stock, but no regimen now or in the future. For each it shows full packs, which a pharmacy may take back, what is left of
an open one, and when the last packs were received.

| Action | Effect |
|---|---|
| Returned, thrown away | Removes some or all of the stock, and records it. At 0 the medicine leaves the list |
| Delete a medicine | Removes it and its stock from every page, after a confirmation. If past regimens or orders name it, they still show it |

A medicine that somebody takes now can't be deleted. Its regimens have to end first.

## Database

SQL for both MySQL and MariaDB, as section 9 of `design.md` asks. Amounts are `DECIMAL(8,2)`, in the unit of the medicine.

| Table | Main columns |
|---|---|
| `person` | `id`, `name`, `archived_at` |
| `medicine` | `id`, `name`, `form` (`TABLET`, `CAPSULE`, `SYRUP`, `SPRAY`), `pack_type` (`STRIP`, `BOTTLE`, `UNIT`), `pack_size`, `pack_price`, `notes`, `deleted_at` |
| `chemical` | `id`, `name` (unique), `action` (what it does), `mechanism` (how it acts) |
| `composition` | `id`, `medicine_id`, `chemical_id`, `strength`, `strength_unit` (`MCG`, `MG`, `G`, `IU`, `PERCENT`), `per_amount`, `position`. Unique: medicine and chemical |
| `regimen` | `id`, `person_id`, `medicine_id`, `morning`, `afternoon`, `evening`, `night`, `day_pattern` (`DAILY`, `WEEKDAYS`, `INTERVAL`, `MONTHLY`), `weekdays`, `interval_days`, `month_day`, `start_date`, `end_date`, `note` |
| `stock_entry` | `id`, `medicine_id`, `entry_date`, `kind`, `amount`, `order_item_id`, `note`, `created_at` |
| `purchase_order` | `id`, `kind` (`MONTHLY`, `EARLY`), `order_date`, `covers_until`, `discount_percent`, `state`, `placed_on`, `expected_on`, `closed_on` |
| `purchase_item` | `id`, `order_id`, `medicine_id`, `pack_type`, `pack_size`, `pack_price`, `suggested_packs`, `ordered_packs`, `received_packs`. Unique: order and medicine |
| `sent_reminder` | `id`, `reminder_key` (unique), `sent_on` |

- Pack and price are repeated in an order, so that a later change doesn't rewrite old orders.
- **A strength is for an amount of the medicine**, in its unit: 500 mg per 1 tablet, 125 mg per 5 ml, 50 mcg per 1 puff. Without a strength, or if it is in percent,
  `per_amount` is empty.
- **A chemical has its plain name, without the salt:** Metformin, not Metformin Hydrochloride. Otherwise it would be there twice.
- `position` is the order on the pack.
- The forecast isn't saved. A household has few medicines, and a count is rarely more than some weeks old.
- The settings are in core's `NVPConfig`.

## Code

| Part | Content |
|---|---|
| `service/stock/Supply` | Stock of each day and the day it runs out. Plain Java without a database, for thorough tests |
| `dao/medicine/Form` | The forms, with their unit, smallest step and usual pack |
| `service/order/OrderPlanner` | Packs to buy, and what runs out early. Also plain Java |
| `service/order/OrderService` | States of orders, and receiving |
| `service/composition/CompositionService` | The chemicals in a medicine |
| `service/need/NeedService` | What a month takes |
| `service/reminder/ReminderService` | Decides which mails are due. `ReminderJob` runs it |

## Refreshing medicine information

A Claude Code skill, `.claude/skills/refresh-medicine-info`, fills in what is missing. It is for the rare case that a medicine was added, and runs when it is asked for:

1. It reads which medicines have no composition, and which chemicals no description.
2. It looks the brands up on the web, and leaves out what isn't clear.
3. It writes `info.json`, from which `make` generates `update.sql`.
4. `apply` saves the schema, and runs the SQL on the server's database in one transaction, with the application's own login.

- **The files stay in `~/.aster/medicine-info/`.** They tell which medicines are at home, and the repository is public.
- **What is there is kept**, unless a correction is asked for.
- An update names each medicine by ID and name, so one that was made for another database fails and changes nothing.
- With `--dev` it works on the local database.

## Later

Appointments, prescriptions and reminders will belong to a person, and a prescription can be linked to regimens. Nothing for them is built now. **Prescriptions will be
files in `data/`, which no backup covers.** That has to be solved before the first one is uploaded.

## To deploy

The mail service comes first. The new schema has to be added to the external configuration of home-backup, or it isn't backed up.

## Open

| Question | Assumed |
|---|---|
| Must any syrup or spray be thrown away some time after opening, although it isn't empty? | No. If so, the medicine needs a number of days after opening, and the order has to count with it |

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2026-12-26 | Draft |
| 2 | 2026-12-26 | Syrups and sprays: forms with their own units and packs |
| 3 | 2026-12-26 | Built. Names of classes and columns as they became, and when a late order gives way |
| 4 | 2026-12-26 | No strength |
| 5 | 2026-12-26 | Prices, cost of an order, and the monthly need |
| 6 | 2026-12-26 | Discount |
| 7 | 2026-12-26 | Packs are rounded so that all medicines end close to the same day |
| 8 | 2026-12-26 | The description is imported data |
| 9 | 2026-12-26 | Tables for chemicals and compositions, instead of three texts of a medicine. A skill that fills them |
| 10 | 2026-12-26 | Monthly doses, 1.1.0 |
| 11 | 2026-12-26 | The list of orders has their medicines, and begins with the last one placed, 1.3.0 |
| 12 | 2026-12-26 | A medicine also tells how long the stock lasts without what is on its way, 1.4.0 |
