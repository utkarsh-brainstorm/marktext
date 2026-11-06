# Association Rule Mining — Taming the Combinatorial Explosion with Apriori

### BDM — Week 10

---

## Index

1. [The Combinatorial Space Explosion](#1-the-combinatorial-space-explosion) — *How a humble shopping list turns into a million-item headache.*
2. [Why ARM Needs a Search Strategy](#2-why-arm-needs-a-search-strategy) — *Brute force is brave, but your laptop is not.*
3. [Frequent Itemsets and Minimum Support](#3-frequent-itemsets-and-minimum-support) — *The bouncer at the club: bring enough friends or stay outside.*
4. [The Apriori Property](#4-the-apriori-property) — *If the parents are unpopular, the kids are not getting invited either.*
5. [Apriori Pruning in Action](#5-apriori-pruning-in-action) — *Ten baskets, five items, and some ruthless decluttering.*
6. [What Did Pruning Save Us](#6-what-did-pruning-save-us) — *The receipt: 23 evaluations we never had to pay for.*
7. [Domain Knowledge as a Second Pruner](#7-domain-knowledge-as-a-second-pruner) — *When common sense joins the search party.*
8. [Practice Questions](#8-practice-questions) — *Because reading notes is not the same as thinking.*

---

## 1. The Combinatorial Space Explosion

Imagine you run a shop with $m$ different products. Every customer walks out with a basket (a *transaction*), and you want to discover which products tend to be bought together. Before any clever mining can start, you must face an uncomfortable truth: the number of *possible* combinations is enormous. This is the **combinatorial space explosion**, and it shows up in two places — the **itemset space** and the **association rule space**.

### 1.1 The Itemset Space

An **itemset** is any non-empty subset of the available items. Each of the $m$ items is either *in* or *out* of a subset, which gives $2^m$ subsets in total. Remove the empty set and we get:

$$
\text{Number of possible itemsets} = 2^m - 1
$$

**Example with $m = 3$, items $\{A, B, C\}$:**

$$
2^3 - 1 = 8 - 1 = 7
$$

Listing them by size:

| Size | Itemsets               | Count |
| ---- | ---------------------- | ----- |
| 1    | {A}, {B}, {C}          | 3     |
| 2    | {A, B}, {A, C}, {B, C} | 3     |
| 3    | {A, B, C}              | 1     |

The sizes add up correctly: $3 + 3 + 1 = 7$.

```plantuml
@startuml
!pragma layout smetana
left to right direction

rectangle "{A}" as A #LightBlue
rectangle "{B}" as B #LightBlue
rectangle "{C}" as C #LightBlue
rectangle "{A,B}" as AB #LightGreen
rectangle "{A,C}" as AC #LightGreen
rectangle "{B,C}" as BC #LightGreen
rectangle "{A,B,C}" as ABC #Khaki

A --> AB
A --> AC
B --> AB
B --> BC
C --> AC
C --> BC
AB --> ABC
AC --> ABC
BC --> ABC

note bottom of ABC
Size 1: 3 itemsets
Size 2: 3 itemsets
Size 3: 1 itemset
Total = 2^3 - 1 = 7
end note

@enduml
```

Each arrow goes from a smaller itemset to a larger one that contains it. Remember this picture — it becomes the map we prune later.

brucks

**Now scale it up.** With only $m = 20$ items:

$$
2^{20} - 1 = 1048576 - 1 = 1048575
$$

More than a million candidate itemsets from just twenty products. The growth is **exponential in $m$** (the number of items), so the problem does not scale gracefully.

| Items ($m$) | Possible itemsets ($2^m - 1$) |
| ----------- | ----------------------------- |
| 3           | 7                             |
| 5           | 31                            |
| 10          | 1023                          |
| 20          | 1048575                       |
| 30          | 1073741823                    |

```vega-lite
{
  "$schema": "https://vega.github.io/schema/vega-lite/v5.json",
  "description": "Number of possible itemsets 2^m - 1 versus number of items m, on a log scale",
  "width": 380,
  "height": 240,
  "data": {
    "values": [
      {"m": 1, "count": 1},
      {"m": 2, "count": 3},
      {"m": 3, "count": 7},
      {"m": 4, "count": 15},
      {"m": 5, "count": 31},
      {"m": 6, "count": 63},
      {"m": 7, "count": 127},
      {"m": 8, "count": 255},
      {"m": 9, "count": 511},
      {"m": 10, "count": 1023},
      {"m": 11, "count": 2047},
      {"m": 12, "count": 4095},
      {"m": 13, "count": 8191},
      {"m": 14, "count": 16383},
      {"m": 15, "count": 32767},
      {"m": 16, "count": 65535},
      {"m": 17, "count": 131071},
      {"m": 18, "count": 262143},
      {"m": 19, "count": 524287},
      {"m": 20, "count": 1048575}
    ]
  },
  "mark": {"type": "line", "point": true, "color": "#8B5CF6"},
  "encoding": {
    "x": {
      "field": "m",
      "type": "quantitative",
      "title": "Number of items (m)"
    },
    "y": {
      "field": "count",
      "type": "quantitative",
      "scale": {"type": "log"},
      "title": "Possible itemsets (log scale)"
    }
  }
}
```

**What the axes represent:** the x-axis is the number of items $m$, and the y-axis is the number of possible itemsets on a **log scale**. A straight line on a log scale means true exponential growth — every extra item *doubles* the space.

### 1.2 The Association Rule Space

An **association rule** has the form $X \rightarrow Y$, where $X$ (the antecedent) and $Y$ (the consequent) are non-empty, **disjoint** itemsets. Every itemset can be split into rules in several ways, so the rule space is *even larger* than the itemset space.

- From the itemset {A, B} we get the rule **A → B** (and also B → A).
- From the itemset {A, B, C} we get rules such as **A → BC** and **AC → B** (and more).

```plantuml
@startuml
!pragma layout smetana
left to right direction

rectangle "Itemset\n{A, B}" as S2 #LightBlue
rectangle "Itemset\n{A, B, C}" as S3 #LightBlue

rectangle "A → B" as r1 #LightGreen
rectangle "B → A" as r2 #LightGreen

rectangle "A → BC" as q1 #Khaki
rectangle "B → AC" as q2 #Khaki
rectangle "C → AB" as q3 #Khaki
rectangle "AB → C" as q4 #Khaki
rectangle "AC → B" as q5 #Khaki
rectangle "BC → A" as q6 #Khaki

S2 --> r1
S2 --> r2
S3 --> q1
S3 --> q2
S3 --> q3
S3 --> q4
S3 --> q5
S3 --> q6

@enduml
```

brucks

**How many rules does a single itemset produce?** A $k$-itemset can be split by choosing which items go to the left side. Any non-empty *proper* subset can be the antecedent, giving:

$$
2^k - 2 \text{ rules}
$$

Check: $k = 2 \Rightarrow 2^2 - 2 = 2$ rules, and $k = 3 \Rightarrow 2^3 - 2 = 6$ rules. This matches the diagram above.

> **Note for Review — Pro-Tip:** The *total* number of rules over $m$ items follows from a neat argument: every item is either in $X$, in $Y$, or in neither, giving $3^m$ assignments. Remove those where $X$ is empty ($2^m$) and those where $Y$ is empty ($2^m$), then add back the doubly-removed case where both are empty ($1$):
>
> $$
> 3^m - 2 \cdot 2^m + 1
> $$
>
> For $m = 3$: $27 - 16 + 1 = 12$ rules (six from the three pairs, plus six from the triple). For $m = 20$: roughly **3.48 billion** rules. This formula often appears in exam counting questions.

### 1.3 Direction Matters

Take the three items $\{A, B, C\}$ with $m = 3$. Even for this tiny set the rules include:

- A → BC and BC → A
- B → AC
- C → AB

(plus AB → C and AC → B, completing the six). Notice that **$X \rightarrow Y$ is not the same rule as $Y \rightarrow X$**. The reason is that the strength of a rule is a *conditional probability*, and conditional probability is not symmetric:

$$
P(B \mid A) \neq P(A \mid B)
$$

Intuitively, "among people who buy A, how many also buy B?" is a different question from "among people who buy B, how many also buy A?". The two answers share the same numerator (how often A and B appear together) but have different denominators (how often A appears versus how often B appears).

---

## 2. Why ARM Needs a Search Strategy

Putting the two explosions together, **Association Rule Mining (ARM)** has to search a space that grows exponentially in the number of items, and then grow even faster once rules are formed. Checking every itemset against every transaction is simply not realistic.

So ARM **requires pruning**: a *search strategy* that throws away large regions of the space without ever looking at them in detail. The rest of this chapter builds exactly such a strategy, and shows how much work it saves.

brucks

---

## 3. Frequent Itemsets and Minimum Support

Before we can prune, we need a precise way to say "this itemset is interesting enough to keep". That measure is **support**.

$$
\text{supp}(X) = \frac{\text{number of transactions containing } X}{\text{total number of transactions}}
$$

An itemset $X$ is called **frequent** if its support reaches a user-chosen threshold, the **minimum support** $s_{min}$:

$$
\text{supp}(X) \geq s_{min}
$$

**Worked example.** Let $s_{min} = 0.5$ and suppose we have six transactions $T_1, T_2, \dots, T_6$. Then $X$ must appear in at least:

$$
0.5 \times 6 = 3 \text{ transactions}
$$

So an itemset appearing in only 2 of the 6 transactions is infrequent, while one appearing in 3 or more qualifies.

> **Note for Review — Pro-Tip:** Work with **support counts** (whole numbers of transactions) whenever you can; they avoid rounding mistakes. Convert the threshold once: $s_{min} \times N$. In the main example below, $40\% \times 10 = 4$ transactions, and an itemset with *exactly* 4 occurrences is still frequent because the condition is "greater than **or equal to**".

---

## 4. The Apriori Property

Here is the big idea that makes pruning possible.

> **Apriori Property:** If an itemset is frequent, then every non-empty subset of that itemset is also frequent.

Why does this hold? Any transaction that contains a larger itemset automatically contains each of its subsets. So a subset can never be *rarer* than the itemset built from it. In symbols, if $X \subseteq Y$:

$$
\text{supp}(X) \geq \text{supp}(Y)
$$

### The contrapositive — the one we actually use

Flip the statement around and it becomes a pruning weapon:

> If an itemset is **infrequent**, then **every superset** of it is also infrequent.

**Example.** Suppose $X = \{A, B\}$ is infrequent. Then every itemset containing both A and B is doomed:

- {A, B} → infrequent
- {A, B, C} → infrequent (superset of {A, B})
- {A, B, C, E} → infrequent (superset of {A, B})

```plantuml
@startuml
!pragma layout smetana
left to right direction

rectangle "X = {A,B}\ninfrequent" as X #Salmon
rectangle "{A,B,C}\ninfrequent" as Y #Salmon
rectangle "{A,B,C,E}\ninfrequent" as Z #Salmon

X --> Y : add C (superset)
Y --> Z : add E (superset)

note bottom of Z
Once X fails, every superset of X fails.
No need to count any of them.
end note

@enduml
```

> **Note for Review — Pro-Tip:** The property works in **one direction only**. "Frequent $\Rightarrow$ all subsets frequent" is guaranteed. The reverse is *not*: two frequent items can still form an infrequent pair. In the example below, B (80%) and C (50%) are both frequent, yet {B, C} (30%) is not. Exams love this trap.

brucks

---

## 5. Apriori Pruning in Action

Time to see the machinery run. We have **$m = 5$ items** (A, B, C, D, E) and ten transactions.

| Transaction | Itemset |
| ----------- | ------- |
| T1          | A, B, C |
| T2          | A, B    |
| T3          | A, C    |
| T4          | B, D    |
| T5          | A, B, C |
| T6          | B, D, E |
| T7          | A, C    |
| T8          | A, B    |
| T9          | B, C, D |
| T10         | A, B    |

The full space has:

$$
2^5 - 1 = 31 \text{ possible itemsets}
$$

We set the **minimum support to 40%**, meaning an itemset must appear in at least **4 out of 10 transactions**.

### Step 1: Evaluate the 1-itemsets

Count how many transactions contain each single item, then convert to a percentage by dividing by 10.

| Candidate | Found in                        | Support Count | Support | Action              |
| --------- | ------------------------------- | ------------- | ------- | ------------------- |
| A         | T1, T2, T3, T5, T7, T8, T10     | 7             | 70%     | Keep                |
| B         | T1, T2, T4, T5, T6, T8, T9, T10 | 8             | 80%     | Keep                |
| C         | T1, T3, T5, T7, T9              | 5             | 50%     | Keep                |
| D         | T4, T6, T9                      | 3             | 30%     | Infrequent, discard |
| E         | T6                              | 1             | 10%     | Infrequent, discard |

The surviving set of frequent 1-itemsets is:

$$
L_1 = \{A, B, C\}
$$

**Here comes the first big saving.** D and E are infrequent, so by the Apriori property *every superset* of D or E is infrequent too. We discard them all **without counting a single one**:

| Infrequent item | Example supersets that are discarded | Action              |
| --------------- | ------------------------------------ | ------------------- |
| D               | AD, BD, CD, DE, BCD                  | Infrequent, discard |
| E               | AE, BCE, ADE, ABCDE                  | Infrequent, discard |

These are only *examples*. Let us count exactly how many itemsets are wiped out:

- Proper supersets of D: choose any subset of the other 4 items to add, excluding the empty choice: $2^4 - 1 = 15$.
- Proper supersets of E: likewise $2^4 - 1 = 15$.
- Itemsets containing **both** D and E (counted twice above): the other 3 items are free, so $2^3 = 8$ (this includes {D, E} itself).

By inclusion–exclusion:

brucks

### Step 2: Evaluate the 2-itemsets

Candidates are now built **only from the survivors** {A, B, C}, which gives just three pairs instead of ten. Count the transactions containing both items:

| Candidate | Found in            | Occurrence | Support | Action                           |
| --------- | ------------------- | ---------- | ------- | -------------------------------- |
| AB        | T1, T2, T5, T8, T10 | 5          | 50%     | Keep                             |
| AC        | T1, T3, T5, T7      | 4          | 40%     | Keep                             |
| BC        | T1, T5, T9          | 3          | 30%     | Infrequent, discard (**pruned**) |

AC sits exactly on the boundary: 4 occurrences equals the required 4, so it survives. BC falls one short and is pruned. The frequent 2-itemsets are:

$$
L_2 = \{AB, AC\}
$$

Here is the support of every itemset examined so far, against the 40% threshold:

```vega-lite
{
  "$schema": "https://vega.github.io/schema/vega-lite/v5.json",
  "description": "Support (%) of each evaluated itemset compared with the 40 percent minimum support threshold",
  "width": 380,
  "height": 260,
  "data": {
    "values": [
      {"itemset": "A", "support": 70, "status": "Frequent"},
      {"itemset": "B", "support": 80, "status": "Frequent"},
      {"itemset": "C", "support": 50, "status": "Frequent"},
      {"itemset": "D", "support": 30, "status": "Infrequent"},
      {"itemset": "E", "support": 10, "status": "Infrequent"},
      {"itemset": "AB", "support": 50, "status": "Frequent"},
      {"itemset": "AC", "support": 40, "status": "Frequent"},
      {"itemset": "BC", "support": 30, "status": "Infrequent"}
    ]
  },
  "layer": [
    {
      "mark": "bar",
      "encoding": {
        "x": {"field": "itemset", "type": "nominal", "sort": null, "title": "Itemset"},
        "y": {"field": "support", "type": "quantitative", "title": "Support (%)", "scale": {"domain": [0, 100]}},
        "color": {
          "field": "status",
          "type": "nominal",
          "title": "Status",
          "scale": {"domain": ["Frequent", "Infrequent"], "range": ["#10B981", "#EF4444"]}
        }
      }
    },
    {
      "mark": {"type": "rule", "strokeDash": [6, 4], "color": "#111827"},
      "encoding": {
        "y": {"datum": 40}
      }
    }
  ]
}
```

**What the axes represent:** each bar is an itemset and its height is its support percentage. The dashed horizontal line marks the **40% minimum support**. Bars at or above the line survive; bars below it are pruned.

### Step 3: Evaluate the 3-itemsets

We started with the five items {A, B, C, D, E}. After Step 1 only {A, B, C} remain, so the *only* possible 3-itemset is {A, B, C}.

Does it deserve a count? No. {A, B, C} is a 3-itemset, but it is a **superset of {B, C}**, and {B, C} was found infrequent in Step 2. By the Apriori property:

$$
\{B, C\} \text{ infrequent} \;\Rightarrow\; \{A, B, C\} \text{ infrequent}
$$

> **Note for Review — Pro-Tip:** If you *did* count it as a sanity check, {A, B, C} appears only in T1 and T5, so its support is $2/10 = 20\%$, comfortably below 40%. Apriori simply lets you reach that conclusion without scanning the data.

### The pruning picture

```plantuml
@startuml
!pragma layout smetana
left to right direction

rectangle "A\n70%" as A #LightGreen
rectangle "B\n80%" as B #LightGreen
rectangle "C\n50%" as C #LightGreen
rectangle "D\n30%" as D #Salmon
rectangle "E\n10%" as E #Salmon

rectangle "AB\n50%" as AB #LightGreen
rectangle "AC\n40%" as AC #LightGreen
rectangle "BC\n30%" as BC #Salmon

rectangle "ABC\nnever counted" as ABC #Salmon
rectangle "22 itemsets containing\nD or E: never counted" as DE #Salmon

A --> AB
B --> AB
A --> AC
C --> AC
B --> BC
C --> BC

BC --> ABC : superset of BC
D --> DE : supersets of D
E --> DE : supersets of E

@enduml
```

Green boxes survived, red boxes were pruned. Notice how the red region swallows a huge part of the lattice the moment D, E, and BC fail.

### Step 4: Summary of all levels

| Level | What remains  | Action                 |
| ----- | ------------- | ---------------------- |
| $L_1$ | A, B, C       | Frequent               |
| $L_2$ | AB, AC        | Frequent               |
| $L_3$ | $\varnothing$ | No frequent 3-itemsets |
| $L_4$ | $\varnothing$ | No frequent 4-itemsets |
| $L_5$ | $\varnothing$ | No frequent 5-itemsets |

Once $L_3$ is empty the search can stop early: a frequent 4-itemset would need all its 3-item subsets to be frequent, and none exist. The same logic kills $L_5$.

> **Note for Review — Pro-Tip:** In the board summary for $L_2$, the entry written next to AB looked like "BC". That cannot be right: BC has only 30% support and was pruned in Step 2. The correct frequent pair is **AC** (40%), which also matches the Step 2 table and the final answer.

brucks

---

## 6. What Did Pruning Save Us

Count the support evaluations we *actually* performed:

$$
\text{Actual support evaluations} = 5 + 3 = 8
$$

Here, 5 are the single items (A, B, C, D, E) and 3 are the pairs (AB, AC, BC). Out of the 31 possible itemsets, the number we never had to evaluate is:

$$
\text{Potential evaluations avoided} = 31 - 8 = 23
$$

These 23 split exactly as: 22 itemsets containing D or E (Step 1) plus 1 more, {A, B, C} (Step 3). The percentage saved is:

$$
\frac{23}{31} \approx 0.742 \approx 74\% \text{ reduction}
$$

```vega-lite
{
  "$schema": "https://vega.github.io/schema/vega-lite/v5.json",
  "description": "Itemsets whose support was counted versus itemsets skipped thanks to Apriori pruning, out of 31",
  "width": 300,
  "height": 240,
  "data": {
    "values": [
      {"outcome": "Support counted", "itemsets": 8},
      {"outcome": "Skipped by pruning", "itemsets": 23}
    ]
  },
  "encoding": {
    "x": {"field": "outcome", "type": "nominal", "sort": null, "title": "", "axis": {"labelAngle": 0}},
    "y": {"field": "itemsets", "type": "quantitative", "title": "Number of itemsets (out of 31)"}
  },
  "layer": [
    {
      "mark": "bar",
      "encoding": {
        "color": {
          "field": "outcome",
          "type": "nominal",
          "legend": null,
          "scale": {"domain": ["Support counted", "Skipped by pruning"], "range": ["#F59E0B", "#10B981"]}
        }
      }
    },
    {
      "mark": {"type": "text", "dy": -8},
      "encoding": {
        "text": {"field": "itemsets", "type": "quantitative"}
      }
    }
  ]
}
```

**The final frequent itemsets** are everything that survived, $L_1 \cup L_2$:

$$
\{A\},\ \{B\},\ \{C\},\ \{AB\},\ \{AC\}
$$

That is five frequent itemsets, and we found them while counting only eight.

> **Note for Review — Pro-Tip:** The final list written on the board was {A, B, AB, AC}, with C left out. But C has 50% support, well above 40%, and it passed Step 1 as a "Keep". It belongs in the answer, and it is also needed: AC being frequent *requires* C to be frequent (Apriori property).

> **Note for Review — Pro-Tip:** Support is symmetric ($\text{supp}(AB)$ is one number), but rules built from {A, B} are not. Using the counts above: $P(B \mid A) = 5/7 \approx 0.714$ while $P(A \mid B) = 5/8 = 0.625$. Same itemset, different rule strength — which is exactly why direction matters in Section 1.3.

---

## 7. Domain Knowledge as a Second Pruner

Step back and look at the strategy as a whole. We began with {A, B, C, D, E}, which gave $2^5 - 1 = 31$ possible itemsets. The **Apriori property** let the data itself shrink that space: each time a small itemset failed, all of its supersets failed with it. The result is that **ARM's search strategy is reduced** from the whole lattice to a thin slice of it.

```plantuml
@startuml
!pragma layout smetana
top to bottom direction

rectangle "Data (transactions)" as data #LightBlue
rectangle "All possible itemsets\n2^5 - 1 = 31" as space #Khaki
rectangle "Apriori property\n(support-based pruning)" as apriori #LightGreen
rectangle "Reduced search strategy\nfor ARM" as arm #LightGreen
rectangle "Prior / domain knowledge\npruning" as domain #Plum

data --> apriori : supplies support counts
space --> apriori
apriori --> arm : reduces
domain --> arm : can also prune

@enduml
```

Apriori prunes using **evidence found in the data**. But **prior or domain knowledge pruning** can be done as well: if the business already knows that certain combinations are meaningless or impossible, those itemsets (and all their supersets) can be removed from the search before any counting begins. Data-driven and knowledge-driven pruning complement each other.

brucks

### The Apriori procedure at a glance

The worked example is one instance of a general level-by-level loop. A vertical layout is used here because the procedure loops back on itself.

```plantuml
@startuml
!pragma layout smetana
top to bottom direction

rectangle "Count support of all 1-itemsets" as c1 #LightBlue
rectangle "Keep frequent ones: L1" as l1 #LightGreen
rectangle "Build candidate (k+1)-itemsets\nfrom the survivors of level k" as gen #LightBlue
rectangle "Prune any candidate that has\nan infrequent subset (no counting)" as prune #Salmon
rectangle "Count support of remaining candidates,\nkeep frequent ones: L(k+1)" as cnt #LightBlue
rectangle "Is L(k+1) empty?" as q #Khaki
rectangle "Stop. Frequent itemsets =\nL1 ∪ L2 ∪ L3 ∪ ..." as stop #LightGreen

c1 --> l1
l1 --> gen
gen --> prune
prune --> cnt
cnt --> q
q --> stop : yes
q --> gen : no, k = k + 1

@enduml
```

---

## 8. Practice Questions

These are not recall questions. Each one asks you to *reason* with the ideas above.

1. **The shrinking budget.** A shop stocks 10 items. After counting the single items, only 6 turn out to be frequent.

   - (a) What is the largest number of itemsets (of any size) that could still turn out to be frequent?
   - (b) Out of the $2^{10} - 1$ possible itemsets, how many can be eliminated without ever counting them?
   - (c) Why is your answer to (a) only an *upper bound*? Use a concrete case from the worked example to explain why many of those itemsets still would not survive.

2. **Lowering the bar.** Return to the ten-transaction table and lower the minimum support from 40% to 30%. Run Apriori again from scratch. What are $L_1$, $L_2$ and $L_3$? Which candidate 3-itemsets are never counted, and exactly which infrequent subset kills each one? Does {A, B, C} get counted this time, and what does its support finally decide?

3. **One itemset, two stories.** Using the table, compute $P(B \mid A)$ and $P(A \mid B)$ from the itemset {A, B}. A manager claims, "{A, B} is frequent, so A → B and B → A are equally good rules." Critique this claim with your numbers. Then, for the full 5-item problem, how many association rules exist in total (hint: each item sits in the antecedent, the consequent, or neither)? How many can be generated from the frequent itemsets of size at least two that Apriori found? What does the ratio tell you about *when* pruning must happen relative to rule generation?

4. **Knowledge versus data.** Suppose the shop manager says, "D and E are two mutually exclusive versions of the same product; no customer ever buys both." Before reading any transaction, how many of the 31 itemsets can she remove using only this knowledge? Now compare this with what the data-driven Apriori run removed in Step 1. Is her knowledge adding anything the data-driven pruning would not have found anyway? Think about what would change if the minimum support were very low.

5. **Top-down or bottom-up?** A colleague proposes searching from the top: "Check the biggest itemset {A, B, C, D, E} first. If it is frequent, every subset is frequent, so we skip counting them all." (a) Which property justifies this reasoning, and why is it logically valid? (b) In *this* dataset, why would the idea fail to save anything, and why do bottom-up methods tend to win when $s_{min}$ is high? (c) Describe a dataset, in words, where the top-down idea would be extremely efficient.
