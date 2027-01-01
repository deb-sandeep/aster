# Stock and orders: UI design

> Format: see [Feature enhancements README](../../README.md)

**Status:** deployed (1.4.1)

The pages of [stock and orders](feature-design.md). One SPA, `meds`, with client core's shell. All names and numbers here are examples.

| Menu | Address | For |
|---|---|---|
| Overview | `/overview` | Do I need to do anything? |
| Order | `/order`, `/order/early`, `/orders` | The monthly order, and [earlier ones](#earlier-orders) |
| Count | `/count`, `/count?order=` | Entering what is really there, or what came with an order |
| Monthly need | `/need` | What a month takes and costs |
| Medicines | `/medicines`, `/medicines/:id`, `/chemicals/:id` | Everything about a medicine, those not in use, and the chemicals in them |
| People | `/people`, `/people/:id` | Who takes what |
| Jobs | `/jobs` | Runs of the job that sends the mails |
| Settings | `/settings` | Order day, delivery, margin, notice |

**Stock is shown as it lies in the box**, on all pages and in the mails: "2 strips, 4 loose" or "1 bottle, 80 ml loose". The sketches below still have plain totals.

**All tables can be sorted and filtered.** A click on a heading sorts up, then down, then as it was. The funnel beside it opens a filter for that column, and is filled while
that is active. Texts are found by any part, and numbers and days by the lowest and the highest. Columns with few values have a list. Stock is compared in packs, whatever the
unit is. The headers are those of client core.

- Rows stay where they are while packs are changed, or one would jump away from under its button.
- Filters only hide rows. The cost and the order are for all medicines, and the page says so. Only the total of Monthly need follows its filter.

**Order and Count also work on a phone**, since they are used at the cupboard and the pharmacy. The others are made for the desktop first.

## Overview

```
Next order: 1 February, in 7 days · 5 medicines                    [Count] [Review order]
! Medicine B 5 mg runs out on 30 January. Buy 1 strip by 27 January.        [Buy early]

Medicine            For            Left   Runs out       today      1 Feb   4 Feb
Medicine B  5 mg    P1                5   30 January     =======      |       |
Medicine A 10 mg    P1, P2           44   16 February    =============|=======|=======
Syrup F             P2           220 ml   16 February    =============|=======|=======
Medicine C  1 mg    P2               30   24 February    =============|=======|===========
Spray G             P1        136 puffs   28 February    =============|=======|=============
```

- The soonest to run out comes first.
- The top line changes with the state: count, order, waiting for delivery, or "Nothing to do until 25 January".
- Bars show three months from today, with a faint line for each Monday and a stronger one, with its date, for the 1st of each month.
- A yellow part goes from the next order until it can arrive. Bars are red if they end before that, and otherwise neutral.
- **What is on its way** is a lighter part after the stock, since it isn't there yet. If the stock ends before it arrives, the days between are red. "Runs out" counts it.
  A truck in the same color, in a column before the bars, tells how much comes and when it is expected.

## Order

```
Order for 1 February · Draft                       [Copy list] [Mark as placed]
Lasts until 10 March. 

Medicine            Left on 1 Feb       Needed   Buy                          Lasts until
Medicine A 10 mg               30           76   [- 4 +] strips of 15         17 March
Medicine B  5 mg               13           38   [- 2 +] strips of 15         15 March
Medicine C  1 mg               23           38   [- 2 +] strips of 10         15 March
Syrup F                    150 ml       380 ml   [- 2 +] bottles of 200 ml    27 March
Spray G                 108 puffs    152 puffs   [- 1 +] unit of 120 puffs    29 March
```

This page is only for the draft: the number of packs can be changed, and "Lasts until" follows. A hint appears if a medicine was never counted. **Mark as placed**
fixes the packs, and leads to the order in [Earlier orders](#earlier-orders), which a button in the toolbar opens too.

Each medicine has a bar, to choose packs that make all medicines last equally long:

- **From today on:** the days that the stock covers, then those that this order adds. A red part has nothing left until the order arrives.
- **A red line** is the day of this order: the order day, or today if that is over.
- **The goal** is a yellow part, from the next order day until the end of delivery and margin. The suggested packs make each bar end as close to its end as possible.
- **Lasts until** says how many days are to spare when the next order arrives, or missing. Bar and date follow each change of the packs.
- Bars show four months, with lines as on Overview.

In this example, the early strip of medicine B has arrived.

- **Cost** is packs times price for each medicine, with the estimated total above the list. It follows each change. What has no price is left out, and the page says so.
- **10% discount** is a tick box beside the total, on for every new order. It applies to the total; the lines show full prices.
- **What is bought has a light green background**, so that it stands out from medicines with 0 packs.
- **Only what to buy**, a tick box above the list, hides medicines with 0 packs. One that is changed to 0 meanwhile stays until the box is ticked again.
- **Copy list** gives plain text for a message to the pharmacy: name and packs, such as "Syrup F: 2 bottles of 200 ml".
- **Buy early** on Overview opens the same page, for an early order with only the medicines that need it.

## Earlier orders

```
Ordered on          Medicines    Price   State                                  Order of 1 February 2027
1 February 2027             5   ₹2,140   On its way   [Received] [Cancelled]    On its way, expected on 4 February.
20 January 2027 Early       1     ₹126   Received                               Medicine A 10 mg   4 strips of 15 tablets   ₹330
1 January 2027              5   ₹2,310   Received                               ...
```

- **Two panes:** all orders on the left, the last one placed first, and the details of one on the right. A click on a row chooses it; at first it is the newest. In a
  narrow window and on a phone, the details are under the list.
- The address has the chosen order, as in `/orders?order=3`. `/order/3`, which mails link to, leads there.
- **Price** is with the discount and the prices of that day: of what came, or until then of what was ordered.
- **Received** opens [Count](#count) with what was ordered. The order is closed only when that is saved there.
- **Cancelled** asks first. Nothing comes then, and the next order makes up for it.

## Count

```
Count · 25 January                                                   [Save]

                     Expected   Full packs      Open pack                        Total
Medicine A 10 mg           44   [ 2 ] strips    [ 12 ] tablets                      42   2 fewer
Medicine B  5 mg            5   [   ] strips    [    ] tablets                           not counted
Syrup F                220 ml   [ 1 ] bottle    [ 50 ] ml      (1/4) (1/2) (3/4)   250 ml   30 ml more
Spray G             136 puffs   [ 1 ] unit      [    ] puffs   as calculated: 16   136 puffs   as expected
```

- **What is there now** has a column of its own, as prominent as the total after saving.
- Full packs and the open one are entered separately, as they are in the box. Aster adds them up.
- The words follow the medicine: strips and tablets, bottles and ml, units and puffs.
- The buttons for a syrup fill in that part of a bottle. The puffs of an open spray can stay empty: then Aster's own number is used.
- An empty line isn't counted and changes nothing.
- **Add or set:** a switch at the top, and the button to save says which: "Add to current stock" or "Update current stock". "Set" is the count above. "Add", which
  the page begins with, takes only what is new and adds it to the stock, without counting the rest. It is recorded as received.
  What came with an order is entered with **Received** in the list of orders, or it would be counted twice.
- **What came with an order:** the same page, with only the medicines of that order and the packs that were ordered filled in. A message asks to check them against what
  really came. It has the day it came and only full packs. **Add to current stock** adds them, closes the order and leads back to it. Overview opens this page too.

## Monthly need

One line for each medicine that somebody takes today: for whom, amount, packs, price of a pack and cost, with the total of a month below. Packs can be a part of
one, such as 4.3 strips. If prices are missing, the page says for how many medicines.

## Medicines

A list with a search, in two parts: **In use** and **Not in use**.

```
Not in use
Medicine              Full packs   Open pack   Last received
Medicine D 20 mg        2 strips   4 tablets   1 December      [Returned] [Thrown away] [Delete]
Syrup H                 1 bottle       80 ml   1 December      [Returned] [Thrown away] [Delete]
```

**Adding a medicine** asks for the form first. It sets the unit and the usual pack, so the rest of the page reads naturally:

```
Brand name [ Syrup F       ]
Form ( ) Tablet  ( ) Capsule  (o) Syrup  ( ) Spray
Pack [ Bottle v ] of [ 200 ] ml
Full bottles you have now [ 1 ]   Other ml, in an open bottle [ 80 ]   (1/4) (1/2) (3/4)
280 ml in all
```

- **What is there now** is asked for at once, as full packs and what is left of an open one. It is the first count. Empty means that it is counted later.
- **The price of a pack**, in rupees, can stay empty. The list and the page of the medicine show it.
- **The composition is never entered by hand**, neither here nor when a medicine is changed. The skill `refresh-medicine-info` adds it.

The page of one medicine has:

- **Notes**, if there are any. **Change** has the name, pack, price and notes.
- **Composition:** each chemical with its strength, what it does and how it acts. It can only be read. The name leads to the page of the chemical.
- **Who takes it**, with doses.
- **Stock history:** counts, deliveries and removals. Each can be deleted if it was wrong.
- **Actions:** add stock, count, correct, and delete.

The page of a chemical has what it does, how it acts, and every medicine that contains it, with strength and stock. It is reached from a medicine.

## People

A card for each person with the medicines of today, three in a row, or one on a phone. The page of one person:

```
P1                                                         [Add medicine]
Medicine A 10 mg    1 - 0 - 0 - 1    every day         since 3 March 2025   [Change dose] [Stop]
Medicine E 60k      1 - 0 - 0 - 0    weekly on Sun     since 1 June 2026    [Change dose] [Stop]
Spray G             2 - 0 - 0 - 2 puffs   every day    since 5 May 2026     [Change dose] [Stop]

Earlier
Medicine A  5 mg    1 - 0 - 0 - 0    every day         January 2024 to 2 March 2025
```

- **Days** are chosen as every day, weekly, every so many days or monthly.
- **Change dose** asks from which day, ends the old regimen and starts the new one.
- **Stop** asks for the last day. If stock is left over, it says so, with a link to "Not in use".
- A mistake is put right with **Correct**, which changes the regimen itself, or **Delete**.

## Setting up

Overview is empty at first, and shows the steps until they are done: people, medicines, who takes what, first count. Adding a medicine to a person can create
the medicine on the way, so most of it happens on the page of the person.

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2026-12-26 | Draft |
| 2 | 2026-12-26 | Syrups and sprays: packs and units instead of strips and tablets |
| 3 | 2026-12-26 | As built |
| 4 | 2026-12-26 | A new medicine comes with its stock, and without a description |
| 5 | 2026-12-26 | No strength: the brand name tells it |
| 6 | 2026-12-26 | Stock as packs and loose |
| 7 | 2026-12-26 | Count can also add |
| 8 | 2026-12-26 | Overview: bars of three months, with weeks and months |
| 9 | 2026-12-26 | Order: bars of stock, order and goal. Smaller text |
| 10 | 2026-12-26 | Prices, cost of an order, and Monthly need |
| 11 | 2026-12-26 | All tables: sorting and filters |
| 12 | 2026-12-26 | Order: 10% discount |
| 13 | 2026-12-26 | Count begins with adding, and its button says what it does |
| 14 | 2026-12-26 | People: three cards in a row |
| 15 | 2026-12-26 | Order: packs that make all medicines end close to the same day |
| 16 | 2026-12-26 | Order: a red line for the day of the order |
| 17 | 2026-12-26 | The description can't be changed by hand |
| 18 | 2026-12-26 | A medicine lists its chemicals, and each has a page |
| 19 | 2026-12-26 | Monthly doses, and "Weekly" instead of "Some weekdays" |
| 20 | 2026-12-26 | Stronger colors for the bars, and the yellow part covers only their lower half |
| 21 | 2026-12-26 | Order: what is bought is highlighted, and can be shown alone |
| 22 | 2026-12-26 | Earlier orders on a page of their own, with details beside the list. What came is entered in Count |
| 23 | 2026-12-26 | Overview: what is on its way is a lighter part of the bar. Count: the current stock has its own column |
| 24 | 2026-12-26 | Overview: a truck for what is on its way |
| 25 | 2027-01-01 | The headers of client core, as in the other applications |
