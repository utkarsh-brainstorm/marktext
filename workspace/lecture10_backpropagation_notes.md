# Training Neural Networks — Backpropagation

### Machine Learning — Lecture 10

---

## Index

- [The Story So Far](#the-story-so-far) — Where we left our network: smart on paper, clueless in practice.
- [Anatomy of the Deep Network](#anatomy-of-the-deep-network) — Counting neurons, matrices and shapes so nothing is "dimension mismatch" later.
- [The Forward Pass](#the-forward-pass) — Four equations, one prediction, zero learning.
- [Measuring Wrongness with the Loss Function](#measuring-wrongness-with-the-loss-function) — Giving the network a report card.
- [Training with Gradient Descent](#training-with-gradient-descent) — The "walk downhill in the fog" strategy.
- [The Gradient Problem](#the-gradient-problem) — We need every gradient, and parameters are hiding very deep.
- [A Toy Function for Backpropagation](#a-toy-function-for-backpropagation) — A deliberately weird network made of sin, exp and cos.
- [Why Direct Differentiation Hurts](#why-direct-differentiation-hurts) — A tale of an easy parameter and a deeply buried one.
- [Breaking the Function into Steps](#breaking-the-function-into-steps) — Dismantling the monster into bite-sized pieces.
- [The Backward Pass](#the-backward-pass) — Passing the blame backwards, one chain-rule link at a time.
- [From Intermediate Gradients to Parameter Gradients](#from-intermediate-gradients-to-parameter-gradients) — Cashing in the blame for actual weight updates.
- [A Numerical Walkthrough](#a-numerical-walkthrough) — Real numbers, so you believe the algebra.
- [Back to the Real Network](#back-to-the-real-network) — Same story, but with vectors and matrices.
- [Practice Questions](#practice-questions) — Five puzzles to make the ideas stick.

---

## The Story So Far

In the previous lecture we met the **shallow neural network**: an input layer, **one** hidden layer containing many neurons, and an output layer. A **deep neural network** simply has **more than one hidden layer**. You create a first hidden layer, then a second one, and you can keep stacking as many hidden layers as you like.

Given an input, the structure of the network lets us **predict** an output. The **weights of the neurons are the learnable parameters**, and together they define the machine learning model.

Today's question is: **how do we train such a network?** This is a challenging task because a neural network has a **lot of parameters**, and every one of them must be tuned.

Think of the network as a huge sound-mixing desk with dozens of knobs. Making noise (a prediction) is easy. Figuring out *which knob to turn, in which direction, and by how much*, so that the output sounds right, is the hard part. Backpropagation is the clever trick that tells us this for every knob at once.

---

## Anatomy of the Deep Network

Let us summarise the deep network from the previous lecture with a concrete example.

- **Input:** $x \in \mathbb{R}^3$, that is, 3 features of a data point.
- **First hidden layer:** 4 neurons, output vector $h_1 \in \mathbb{R}^4$.
- **Second hidden layer:** 5 neurons, output vector $h_2 \in \mathbb{R}^5$.
- **Third hidden layer:** 3 neurons, output vector $h_3 \in \mathbb{R}^3$.
- **Output layer:** 2 neurons, output vector $y \in \mathbb{R}^2$.

The layers are **fully connected**: every neuron is connected to **all** the neurons (or inputs) of the previous layer. Every layer except the output also gets a **bias neuron** (a constant input of $1$) whose connections carry the bias weights.

The diagram below shows the structure. To keep it readable, the bias neurons and their connections are not drawn.

```plantuml
@startuml
!pragma layout smetana
left to right direction

circle "x1" as x1 #LightYellow
circle "x2" as x2 #LightYellow
circle "x3" as x3 #LightYellow

circle "h1(1)" as a1 #LightBlue
circle "h1(2)" as a2 #LightBlue
circle "h1(3)" as a3 #LightBlue
circle "h1(4)" as a4 #LightBlue

circle "h2(1)" as b1 #LightBlue
circle "h2(2)" as b2 #LightBlue
circle "h2(3)" as b3 #LightBlue
circle "h2(4)" as b4 #LightBlue
circle "h2(5)" as b5 #LightBlue

circle "h3(1)" as c1 #LightBlue
circle "h3(2)" as c2 #LightBlue
circle "h3(3)" as c3 #LightBlue

circle "y1" as y1 #LightGreen
circle "y2" as y2 #LightGreen

x1 --> a1
x1 --> a2
x1 --> a3
x1 --> a4
x2 --> a1
x2 --> a2
x2 --> a3
x2 --> a4
x3 --> a1
x3 --> a2
x3 --> a3
x3 --> a4

a1 --> b1
a1 --> b2
a1 --> b3
a1 --> b4
a1 --> b5
a2 --> b1
a2 --> b2
a2 --> b3
a2 --> b4
a2 --> b5
a3 --> b1
a3 --> b2
a3 --> b3
a3 --> b4
a3 --> b5
a4 --> b1
a4 --> b2
a4 --> b3
a4 --> b4
a4 --> b5

b1 --> c1
b1 --> c2
b1 --> c3
b2 --> c1
b2 --> c2
b2 --> c3
b3 --> c1
b3 --> c2
b3 --> c3
b4 --> c1
b4 --> c2
b4 --> c3
b5 --> c1
b5 --> c2
b5 --> c3

c1 --> y1
c1 --> y2
c2 --> y1
c2 --> y2
c3 --> y1
c3 --> y2

@enduml
```

### Weights and Biases

- **Biases:** $\beta_0$ belongs to the first hidden layer, $\beta_1$ to the second, $\beta_2$ to the third and $\beta_3$ to the output layer.
- **Weight matrices:** $\Omega_0$ connects the input to the first hidden layer, $\Omega_1$ connects layer 1 to layer 2, $\Omega_2$ connects layer 2 to layer 3, and $\Omega_3$ connects layer 3 to the output.

A weight matrix always has **(number of neurons in this layer) rows** and **(number of neurons in the previous layer) columns**. That is why $\Omega_0$ is $4 \times 3$: 4 neurons here, 3 inputs before.

| Quantity | Meaning | Shape |
| -------- | ------- | ----- |
| $x$ | input | $3 \times 1$ |
| $\Omega_0$ | input → hidden 1 | $4 \times 3$ |
| $\beta_0$ | bias of hidden 1 | $4 \times 1$ |
| $h_1$ | output of hidden 1 | $4 \times 1$ |
| $\Omega_1$ | hidden 1 → hidden 2 | $5 \times 4$ |
| $\beta_1$ | bias of hidden 2 | $5 \times 1$ |
| $h_2$ | output of hidden 2 | $5 \times 1$ |
| $\Omega_2$ | hidden 2 → hidden 3 | $3 \times 5$ |
| $\beta_2$ | bias of hidden 3 | $3 \times 1$ |
| $h_3$ | output of hidden 3 | $3 \times 1$ |
| $\Omega_3$ | hidden 3 → output | $2 \times 3$ |
| $\beta_3$ | bias of output | $2 \times 1$ |
| $y$ | network output | $2 \times 1$ |

> **Note for Review**
> Pro-Tip: Shape-checking is the fastest way to catch mistakes. Count the parameters: weights $= 12 + 20 + 15 + 6 = 53$ and biases $= 4 + 5 + 3 + 2 = 14$, so this small network already has $67$ learnable parameters. Real networks have millions, which is why a systematic method for gradients is essential.

---

## The Forward Pass

With the sizes fixed, the whole network is defined by **four equations**:

$$
h_1 = a(\beta_0 + \Omega_0 x)
$$

$$
h_2 = a(\beta_1 + \Omega_1 h_1)
$$

$$
h_3 = a(\beta_2 + \Omega_2 h_2)
$$

$$
y = \beta_3 + \Omega_3 h_3
$$

Here $a(\cdot)$ is the activation function. The output layer uses **no activation function**, so $y$ is just the linear expression. The input to each layer is the output of the previous one.

Given any input $x$, we can implement these four equations and obtain the output. This process, which maps $x \to y$, is called the **forward pass**.

### What the matrix multiplication really does (first layer)

For the first layer, $\Omega_0$ is $4 \times 3$ and $x$ is $3 \times 1$, so the product is $4 \times 1$, which matches $\beta_0$:

$$
\beta_0 + \Omega_0 x =
\begin{pmatrix} \beta_{0,1} \\ \beta_{0,2} \\ \beta_{0,3} \\ \beta_{0,4} \end{pmatrix}
+
\begin{pmatrix}
\omega_{11} & \omega_{12} & \omega_{13} \\
\omega_{21} & \omega_{22} & \omega_{23} \\
\omega_{31} & \omega_{32} & \omega_{33} \\
\omega_{41} & \omega_{42} & \omega_{43}
\end{pmatrix}
\begin{pmatrix} x_1 \\ x_2 \\ x_3 \end{pmatrix}
$$

$$
=
\begin{pmatrix}
\beta_{0,1} + \omega_{11}x_1 + \omega_{12}x_2 + \omega_{13}x_3 \\
\beta_{0,2} + \omega_{21}x_1 + \omega_{22}x_2 + \omega_{23}x_3 \\
\beta_{0,3} + \omega_{31}x_1 + \omega_{32}x_2 + \omega_{33}x_3 \\
\beta_{0,4} + \omega_{41}x_1 + \omega_{42}x_2 + \omega_{43}x_3
\end{pmatrix}
$$

Row $j$ of $\Omega_0$ holds the weights of neuron $j$. Then $a(\cdot)$ is applied to each of the 4 entries separately, which gives $h_1$. The same pattern repeats with shapes $(5\times4)(4\times1)$, $(3\times5)(5\times1)$ and $(2\times3)(3\times1)$ in the later layers.

### One compact equation

Substituting each equation into the next, starting from the output:

$$
y = \beta_3 + \Omega_3 h_3
$$

$$
y = \beta_3 + \Omega_3\, a(\beta_2 + \Omega_2 h_2)
$$

$$
y = \beta_3 + \Omega_3\, a\big(\beta_2 + \Omega_2\, a(\beta_1 + \Omega_1 h_1)\big)
$$

$$
y = \beta_3 + \Omega_3\, a\Big(\beta_2 + \Omega_2\, a\big(\beta_1 + \Omega_1\, a(\beta_0 + \Omega_0 x)\big)\Big)
$$

This one equation links the input $x$, the output $y$ and **all** the weights. Collect every parameter into a single set:

$$
\phi = \{\beta_0, \beta_1, \beta_2, \beta_3, \Omega_0, \Omega_1, \Omega_2, \Omega_3\}
$$

so the network is simply a function

$$
y = f(x, \phi)
$$

Given $\phi$ and an input, the forward pass produces the output.

> **Note for Review**
> Pro-Tip: Exams love the question "what are the shapes of $\Omega_k$ and $\beta_k$?". Remember: rows = neurons in the *current* layer, columns = neurons in the *previous* layer, and $\beta_k$ has as many entries as there are rows.

---

## Measuring Wrongness with the Loss Function

Suppose we have a dataset of $n$ points $\{(x_i, y_i)\}_{i=1}^{n}$. For each input $x_i$, the forward pass gives a **predicted output** $\hat{y}_i$. We are solving a **regression** problem here, so we compare the prediction with the ground-truth output.

Since the outputs are vectors, the comparison uses the squared 2-norm:

$$
\ell(\phi) = \frac{1}{n}\sum_{i=1}^{n} \|\hat{y}_i - y_i\|_2^2
$$

$$
= \frac{1}{n}\sum_{i=1}^{n} \|f(x_i, \phi) - y_i\|_2^2
$$

Write it as an average of per-sample losses:

$$
\ell(\phi) = \frac{1}{n}\sum_{i=1}^{n} \ell_i(\phi), \qquad \ell_i(\phi) = \|f(x_i, \phi) - y_i\|_2^2
$$

Here $\ell_i$ is the squared difference between the predicted vector and the ground-truth vector for the $i$-th data point. The loss is a function of the **parameters $\phi$**: change the weights and the predictions, and therefore the loss, change.

### The learning task

> Given the dataset $\{(x_i, y_i)\}_{i=1}^{n}$, find the **optimal parameters** $\phi^*$ that minimise the loss.

If we can solve this, then for any new input we can compute the predicted output. If the architecture and the optimisation strategy are both good, the accuracy on unseen test points will be high.

---

## Training with Gradient Descent

The question is how to find $\phi^*$. We go back to basics and apply **gradient descent**. We have already seen many variants of it. Whichever variant we choose, all we need is the **gradient of the loss with respect to every learnable parameter**.

Start from an initial set of weights $\phi_0$. (How to initialise the weights of a neural network is discussed later.) At the $t$-th iteration, let $B_t$ be the $t$-th batch of data. The update is:

$$
\phi_{t+1} \leftarrow \phi_t - \alpha \sum_{i \in B_t} \frac{\partial \ell_i(\phi)}{\partial \phi}\bigg|_{\phi_t}
$$

where $\alpha$ is the learning rate, and the gradient is evaluated at the current parameters $\phi_t$.

There are two kinds of parameters, **biases** $\beta_k$ and **weights** $\Omega_k$, and each has its own update rule. The iteration number is written as a superscript, because there are many $\beta$'s and $\Omega$'s and the subscript $k$ is already taken for the layer:

$$
\beta_k^{\,t+1} \leftarrow \beta_k^{\,t} - \alpha \sum_{i \in B_t} \frac{\partial \ell_i}{\partial \beta_k}
$$

$$
\Omega_k^{\,t+1} \leftarrow \Omega_k^{\,t} - \alpha \sum_{i \in B_t} \frac{\partial \ell_i}{\partial \Omega_k}
$$

> **Note for Review**
> Pro-Tip: Gradient descent, mini-batch variants, momentum and so on are all *interchangeable optimisers*. They all consume the same ingredient: $\frac{\partial \ell_i}{\partial \beta_k}$ and $\frac{\partial \ell_i}{\partial \Omega_k}$. Backpropagation is how we produce that ingredient.

---

## The Gradient Problem

So the entire training problem reduces to one question:

> Given a neural network and a batch of data points, how do we **efficiently** find the gradient of the loss with respect to **each** weight and bias?

The answer is the **backpropagation algorithm**. You could invent your own method, but backpropagation is the famous, standard one. To understand its idea, we first study it on a very simplified example, and then return to the real neural network.

---

## A Toy Function for Backpropagation

Take a function $f$ with an input $x$ and parameters $\beta_0, \omega_0, \beta_1, \omega_1, \beta_2, \omega_2, \beta_3, \omega_3$. It has the same nested structure as our network, but every quantity is a **scalar**, and we choose the activation functions ourselves: **sine** first, **exponential** second and **cosine** third.

$$
f(x, \phi) = \beta_3 + \omega_3 \cos\Big(\beta_2 + \omega_2 \exp\big(\beta_1 + \omega_1 \sin(\beta_0 + \omega_0 x)\big)\Big)
$$

The loss over the dataset is

$$
L(\phi) = \sum_{i=1}^{n} \big(f(x_i, \phi) - y_i\big)^2
$$

with the per-sample loss $\ell_i = \big(f(x_i, \phi) - y_i\big)^2$.

What we need, for $k = 0, 1, 2, 3$, are the partial derivatives

$$
\frac{\partial \ell_i}{\partial \beta_k}, \qquad \frac{\partial \ell_i}{\partial \omega_k}
$$

because with these we can apply gradient descent directly.

> **Note for Review**
> Pro-Tip: The choice of activation function is itself a **hyperparameter**. We pick the one that gives the best performance. However, we should keep in mind the **range of the output** we expect, and choose the activation accordingly. Sigmoid and ReLU are not the only options, and any differentiable function can serve here.

---

## Why Direct Differentiation Hurts

**The easy case, $\beta_3$.** Since $\beta_3$ sits right at the outside of the expression:

$$
\frac{\partial \ell_i}{\partial \beta_3} = 2\big(f(x_i, \phi) - y_i\big)\frac{\partial f}{\partial \beta_3}
$$

Because no other term contains $\beta_3$, we have $\frac{\partial f}{\partial \beta_3} = 1$, so

$$
\frac{\partial \ell_i}{\partial \beta_3} = 2\big(f(x_i, \phi) - y_i\big)
$$

**The hard case, $\beta_0$.** Now consider

$$
\frac{\partial \ell_i}{\partial \beta_0} = 2\big(f(x_i, \phi) - y_i\big)\frac{\partial f}{\partial \beta_0}
$$

Here $\beta_0$ is buried deep inside the function: $\omega_3$ multiplies a cosine, which contains an exponential, which contains a sine, which finally contains $\beta_0$. It is a **composition of multiple functions**. Differentiating it analytically in one go gives a long expression:

$$
\frac{\partial f}{\partial \beta_0} = -\,\omega_3 \sin(f_2)\cdot \omega_2\, e^{f_1} \cdot \omega_1 \cos(f_0)
$$

where $f_0, f_1, f_2$ are the inner expressions (defined in the next section). For a deeper network this expression grows, and each parameter's derivative would **recompute the same inner pieces** again and again.

So we need a **clever trick** to obtain all the gradient values without repeating work.

---

## Breaking the Function into Steps

The toy function looks like a neural network: the output is $\beta_3 + \omega_3(\cdots)$, with cosine, exponential and sine as the three activation functions. It follows exactly the same equations as before, except that the input and all the weights are **scalars** and the activations are specified.

So we simplify the calculation by **breaking it into parts**, one operation at a time:

$$
f_0 = \beta_0 + \omega_0 x
$$

$$
h_1 = \sin(f_0)
$$

$$
f_1 = \beta_1 + \omega_1 h_1
$$

$$
h_2 = \exp(f_1)
$$

$$
f_2 = \beta_2 + \omega_2 h_2
$$

$$
h_3 = \cos(f_2)
$$

$$
f_3 = \beta_3 + \omega_3 h_3
$$

The output is $f_3$ (we use the name $f_3$ instead of $y$ for the prediction), and the loss is

$$
\ell_i = (f_3 - y_i)^2
$$

The computation forms a **chain**, called the **computation graph**: $x \to f_0 \to h_1 \to f_1 \to h_2 \to f_2 \to h_3 \to f_3 \to \ell_i$.

```plantuml
@startuml
!pragma layout smetana
top to bottom direction

usecase "x" as X #LightYellow
rectangle "f0 = β0 + ω0·x" as F0 #LightBlue
rectangle "h1 = sin(f0)" as H1 #LightGreen
rectangle "f1 = β1 + ω1·h1" as F1 #LightBlue
rectangle "h2 = exp(f1)" as H2 #LightGreen
rectangle "f2 = β2 + ω2·h2" as F2 #LightBlue
rectangle "h3 = cos(f2)" as H3 #LightGreen
rectangle "f3 = β3 + ω3·h3" as F3 #LightBlue
usecase "ℓi = (f3 − yi)²" as L #Salmon

database "β0, ω0" as P0 #LightGray
database "β1, ω1" as P1 #LightGray
database "β2, ω2" as P2 #LightGray
database "β3, ω3" as P3 #LightGray

X --> F0
F0 --> H1
H1 --> F1
F1 --> H2
H2 --> F2
F2 --> H3
H3 --> F3
F3 --> L

P0 ..> F0
P1 ..> F1
P2 ..> F2
P3 ..> F3

@enduml
```

(The diagram is drawn vertically because the chain is too long to fit an A4 page width.)

Now we want all the derivatives of $\ell_i$ with respect to $\beta_0, \omega_0, \beta_1, \omega_1, \beta_2, \omega_2, \beta_3, \omega_3$. The tool is the **chain rule** from calculus.

---

## The Backward Pass

### The chain rule idea

If $\ell_i$ depends directly on $f_3$, and $f_3$ depends directly on $h_3$, then the effect of $h_3$ on $\ell_i$ is the product of two simple effects:

$$
\frac{\partial \ell_i}{\partial h_3} = \frac{\partial f_3}{\partial h_3}\cdot\frac{\partial \ell_i}{\partial f_3}
$$

Think of it as a **blame game**. The final error $\ell_i$ blames $f_3$ by some amount. $f_3$ then passes on a share of that blame to $h_3$, scaled by how strongly $h_3$ influences $f_3$. $h_3$ passes a share to $f_2$, and so on. Each station only needs to know two things: the blame it **received** and its **own local sensitivity**.

### Step by step, from the end

**Step 1.** $\ell_i$ is a direct function of $f_3$:

$$
\frac{\partial \ell_i}{\partial f_3} = 2(f_3 - y_i)
$$

**Step 2.** Move one step back to $h_3$. We already have $\frac{\partial \ell_i}{\partial f_3}$, and the new local derivative is $\frac{\partial f_3}{\partial h_3} = \omega_3$ (from $f_3 = \beta_3 + \omega_3 h_3$):

$$
\frac{\partial \ell_i}{\partial h_3} = \frac{\partial f_3}{\partial h_3}\cdot\frac{\partial \ell_i}{\partial f_3} = 2\,\omega_3\,(f_3 - y_i)
$$

**Step 3.** Move to $f_2$. Since $h_3 = \cos(f_2)$, the new local derivative is $\frac{\partial h_3}{\partial f_2} = -\sin(f_2)$:

$$
\frac{\partial \ell_i}{\partial f_2} = \frac{\partial h_3}{\partial f_2}\cdot\frac{\partial \ell_i}{\partial h_3} = -\sin(f_2)\cdot 2\,\omega_3\,(f_3 - y_i)
$$

**Step 4.** Move to $h_2$. Since $f_2 = \beta_2 + \omega_2 h_2$, the local derivative is $\omega_2$:

$$
\frac{\partial \ell_i}{\partial h_2} = \frac{\partial f_2}{\partial h_2}\cdot\frac{\partial \ell_i}{\partial f_2} = \omega_2 \cdot \frac{\partial \ell_i}{\partial f_2}
$$

**Step 5.** Move to $f_1$. Since $h_2 = \exp(f_1)$, the local derivative is $\exp(f_1)$:

$$
\frac{\partial \ell_i}{\partial f_1} = \frac{\partial h_2}{\partial f_1}\cdot\frac{\partial \ell_i}{\partial h_2} = \exp(f_1)\cdot\frac{\partial \ell_i}{\partial h_2}
$$

**Step 6.** Move to $h_1$. Since $f_1 = \beta_1 + \omega_1 h_1$, the local derivative is $\omega_1$:

$$
\frac{\partial \ell_i}{\partial h_1} = \frac{\partial f_1}{\partial h_1}\cdot\frac{\partial \ell_i}{\partial f_1} = \omega_1\cdot\frac{\partial \ell_i}{\partial f_1}
$$

**Step 7.** Move to $f_0$. Since $h_1 = \sin(f_0)$, the local derivative is $\cos(f_0)$:

$$
\frac{\partial \ell_i}{\partial f_0} = \frac{\partial h_1}{\partial f_0}\cdot\frac{\partial \ell_i}{\partial h_1} = \cos(f_0)\cdot\frac{\partial \ell_i}{\partial h_1}
$$

At **every** step, the factor on the right is already available from the previous step. So each step requires finding only **one new gradient**: the local derivative between two neighbouring nodes. This is why we start from the end and **propagate gradients in the backward direction**, hence the name **backpropagation**.

### The gradient computation graph

The gradient graph has 8 nodes: $\ell_i, f_3, h_3, f_2, h_2, f_1, h_1, f_0$. Moving along the chain, each node's gradient is the previous node's gradient multiplied by the local derivative written on the arrow. The branches to the side are the parameter gradients, explained in the next section.

```plantuml
@startuml
!pragma layout smetana
top to bottom direction

usecase "ℓi" as L #LightYellow

rectangle "∂ℓ/∂f3" as gf3 #LightBlue
rectangle "∂ℓ/∂h3" as gh3 #LightBlue
rectangle "∂ℓ/∂f2" as gf2 #LightBlue
rectangle "∂ℓ/∂h2" as gh2 #LightBlue
rectangle "∂ℓ/∂f1" as gf1 #LightBlue
rectangle "∂ℓ/∂h1" as gh1 #LightBlue
rectangle "∂ℓ/∂f0" as gf0 #LightBlue

usecase "∂ℓ/∂β3" as gb3 #Salmon
usecase "∂ℓ/∂ω3" as gw3 #Salmon
usecase "∂ℓ/∂β2" as gb2 #Salmon
usecase "∂ℓ/∂ω2" as gw2 #Salmon
usecase "∂ℓ/∂β1" as gb1 #Salmon
usecase "∂ℓ/∂ω1" as gw1 #Salmon
usecase "∂ℓ/∂β0" as gb0 #Salmon
usecase "∂ℓ/∂ω0" as gw0 #Salmon

L --> gf3 : start
gf3 --> gh3 : ∂f3/∂h3
gh3 --> gf2 : ∂h3/∂f2
gf2 --> gh2 : ∂f2/∂h2
gh2 --> gf1 : ∂h2/∂f1
gf1 --> gh1 : ∂f1/∂h1
gh1 --> gf0 : ∂h1/∂f0

gf3 --> gb3 : ∂f3/∂β3
gf3 --> gw3 : ∂f3/∂ω3
gf2 --> gb2 : ∂f2/∂β2
gf2 --> gw2 : ∂f2/∂ω2
gf1 --> gb1 : ∂f1/∂β1
gf1 --> gw1 : ∂f1/∂ω1
gf0 --> gb0 : ∂f0/∂β0
gf0 --> gw0 : ∂f0/∂ω0

@enduml
```

> **Note for Review**
> Pro-Tip: This often appears on exams regarding backpropagation. Remember that the *intermediate* gradients ($\partial\ell/\partial f_k$, $\partial\ell/\partial h_k$) are only stepping stones. They are computed once, in a single backward sweep, and **reused** by every parameter that sits at or before that point. Also remember that the local derivatives (like $\cos(f_0)$ or $\exp(f_1)$) need the **values from the forward pass**, so those values must be stored.

---

## From Intermediate Gradients to Parameter Gradients

Our real goal is $\frac{\partial \ell_i}{\partial \beta_k}$ and $\frac{\partial \ell_i}{\partial \omega_k}$. Each $f_k$ is a direct function of its own $\beta_k$ and $\omega_k$, so one more application of the chain rule, branching off the main chain, finishes the job.

**Output layer ($k = 3$).** Since $f_3 = \beta_3 + \omega_3 h_3$:

$$
\frac{\partial \ell_i}{\partial \omega_3} = \frac{\partial f_3}{\partial \omega_3}\cdot\frac{\partial \ell_i}{\partial f_3} = h_3 \cdot 2(f_3 - y_i)
$$

$$
\frac{\partial \ell_i}{\partial \beta_3} = \frac{\partial f_3}{\partial \beta_3}\cdot\frac{\partial \ell_i}{\partial f_3} = 1 \cdot 2(f_3 - y_i)
$$

**Layer 2.** Since $f_2 = \beta_2 + \omega_2 h_2$:

$$
\frac{\partial \ell_i}{\partial \omega_2} = h_2\cdot\frac{\partial \ell_i}{\partial f_2}, \qquad \frac{\partial \ell_i}{\partial \beta_2} = \frac{\partial \ell_i}{\partial f_2}
$$

**Layer 1.** Since $f_1 = \beta_1 + \omega_1 h_1$:

$$
\frac{\partial \ell_i}{\partial \omega_1} = \frac{\partial f_1}{\partial \omega_1}\cdot\frac{\partial \ell_i}{\partial f_1} = h_1\cdot\frac{\partial \ell_i}{\partial f_1}, \qquad \frac{\partial \ell_i}{\partial \beta_1} = \frac{\partial \ell_i}{\partial f_1}
$$

**Layer 0.** Since $f_0 = \beta_0 + \omega_0 x$:

$$
\frac{\partial \ell_i}{\partial \omega_0} = \frac{\partial f_0}{\partial \omega_0}\cdot\frac{\partial \ell_i}{\partial f_0} = x\cdot\frac{\partial \ell_i}{\partial f_0}, \qquad \frac{\partial \ell_i}{\partial \beta_0} = \frac{\partial \ell_i}{\partial f_0}
$$

Notice that for $\omega_0$ we do **not** need to go back along the chain again. We just keep $\frac{\partial \ell_i}{\partial f_0}$ ready and multiply it by $\frac{\partial f_0}{\partial \omega_0}$.

### The two universal rules

For every layer $k = 0, 1, 2, 3$:

$$
\frac{\partial \ell_i}{\partial \beta_k} = \frac{\partial \ell_i}{\partial f_k}, \qquad \frac{\partial \ell_i}{\partial \omega_k} = (\text{input to layer } k)\cdot\frac{\partial \ell_i}{\partial f_k}
$$

where the input to layer $k$ is $h_k$ for $k = 1, 2, 3$ and the original input $x$ for $k = 0$.

### Complete table of gradients

Using $\delta = f_3 - y_i$ for brevity:

| Parameter | Gradient |
| --------- | -------- |
| $\beta_3$ | $2\delta$ |
| $\omega_3$ | $2\,h_3\,\delta$ |
| $\beta_2$ | $-2\,\omega_3 \sin(f_2)\,\delta$ |
| $\omega_2$ | $-2\,\omega_3 \sin(f_2)\,h_2\,\delta$ |
| $\beta_1$ | $-2\,\omega_3\,\omega_2 \sin(f_2)\, e^{f_1}\,\delta$ |
| $\omega_1$ | $-2\,\omega_3\,\omega_2 \sin(f_2)\, e^{f_1}\,h_1\,\delta$ |
| $\beta_0$ | $-2\,\omega_3\,\omega_2\,\omega_1 \sin(f_2)\, e^{f_1}\cos(f_0)\,\delta$ |
| $\omega_0$ | $-2\,\omega_3\,\omega_2\,\omega_1 \sin(f_2)\, e^{f_1}\cos(f_0)\,x\,\delta$ |

Compare the $\beta_0$ row with the expression we got from direct differentiation earlier. They are identical, but backpropagation reached it by reusing earlier results instead of starting over.

> **Note for Review**
> Pro-Tip: Notice the pattern: deeper parameters have **longer products** of local derivatives. If any factor in that product is close to $0$ (for example $\cos(f_0) \approx 0$), the gradient of every earlier parameter gets squashed. This observation is the root of the famous "vanishing gradient" issue in deep networks.

---

## A Numerical Walkthrough

Let us test the algorithm with concrete numbers. Take

$$
x = 1,\quad y_i = 1,\quad \beta_0 = \beta_1 = \beta_2 = \beta_3 = 0,\quad \omega_0 = \frac{\pi}{6} \approx 0.5236,\quad \omega_1 = \omega_2 = \omega_3 = 1
$$

**Forward pass** (values are rounded):

| Step | Computation | Value |
| ---- | ----------- | ----- |
| $f_0$ | $0 + 0.5236 \times 1$ | $0.5236$ |
| $h_1$ | $\sin(0.5236)$ | $0.5000$ |
| $f_1$ | $0 + 1 \times 0.5$ | $0.5000$ |
| $h_2$ | $e^{0.5}$ | $1.6487$ |
| $f_2$ | $0 + 1 \times 1.6487$ | $1.6487$ |
| $h_3$ | $\cos(1.6487)$ | $-0.0778$ |
| $f_3$ | $0 + 1 \times (-0.0778)$ | $-0.0778$ |
| $\ell_i$ | $(-0.0778 - 1)^2$ | $1.1618$ |

**Backward pass**, starting with $\delta = f_3 - y_i = -1.0778$:

| Gradient | Computation | Value |
| -------- | ----------- | ----- |
| $\partial\ell/\partial f_3$ | $2 \times (-1.0778)$ | $-2.1557$ |
| $\partial\ell/\partial h_3$ | $\omega_3 \times (-2.1557)$ | $-2.1557$ |
| $\partial\ell/\partial f_2$ | $-\sin(1.6487) \times (-2.1557) = -0.9970 \times (-2.1557)$ | $2.1492$ |
| $\partial\ell/\partial h_2$ | $\omega_2 \times 2.1492$ | $2.1492$ |
| $\partial\ell/\partial f_1$ | $e^{0.5} \times 2.1492 = 1.6487 \times 2.1492$ | $3.5434$ |
| $\partial\ell/\partial h_1$ | $\omega_1 \times 3.5434$ | $3.5434$ |
| $\partial\ell/\partial f_0$ | $\cos(0.5236) \times 3.5434 = 0.8660 \times 3.5434$ | $3.0686$ |

**Parameter gradients** (multiply the matching intermediate gradient by the layer's input):

| Parameter | Computation | Value |
| --------- | ----------- | ----- |
| $\partial\ell/\partial\beta_3$ | $-2.1557$ | $-2.1557$ |
| $\partial\ell/\partial\omega_3$ | $h_3 \times (-2.1557) = (-0.0778)(-2.1557)$ | $0.1678$ |
| $\partial\ell/\partial\beta_2$ | $2.1492$ | $2.1492$ |
| $\partial\ell/\partial\omega_2$ | $h_2 \times 2.1492 = 1.6487 \times 2.1492$ | $3.5434$ |
| $\partial\ell/\partial\beta_1$ | $3.5434$ | $3.5434$ |
| $\partial\ell/\partial\omega_1$ | $h_1 \times 3.5434 = 0.5 \times 3.5434$ | $1.7717$ |
| $\partial\ell/\partial\beta_0$ | $3.0686$ | $3.0686$ |
| $\partial\ell/\partial\omega_0$ | $x \times 3.0686 = 1 \times 3.0686$ | $3.0686$ |

**Sanity check** using the direct formula for $\beta_0$:

$$
\frac{\partial \ell}{\partial \beta_0} = -2\,\omega_3\,\omega_2\,\omega_1 \sin(f_2)\, e^{f_1}\cos(f_0)\,\delta
$$

$$
= -2 \times 1 \times 1 \times 1 \times 0.9970 \times 1.6487 \times 0.8660 \times (-1.0778) \approx 3.0686
$$

Both routes agree. One gradient step with $\alpha$ would then move $\beta_0$ to $\beta_0 - \alpha \times 3.0686$, and similarly for the other seven parameters.

---

## Back to the Real Network

The neural network we started with has **exactly the same structure** as the toy function. The differences are only these:

- The input $x$ is a **vector**, not a scalar.
- The biases $\beta_k$ are **vectors**, not scalars.
- The weights $\Omega_k$ are **matrices**, not scalars.
- The activation function $a(\cdot)$ is a general choice rather than sin, exp and cos.

Its computation graph is the same chain:

$$
f_0 = \beta_0 + \Omega_0 x,\quad h_1 = a(f_0),\quad f_1 = \beta_1 + \Omega_1 h_1,\quad h_2 = a(f_1)
$$

$$
f_2 = \beta_2 + \Omega_2 h_2,\quad h_3 = a(f_2),\quad f_3 = \beta_3 + \Omega_3 h_3 = y,\quad \ell_i = \|f_3 - y_i\|_2^2
$$

The backward pass runs from $\ell_i$ back to $f_0$, and every parameter gradient is read off the chain exactly as above. The gradient of a parameter has the **same shape as the parameter itself**: $\frac{\partial \ell_i}{\partial \Omega_0}$ is $4 \times 3$, $\frac{\partial \ell_i}{\partial \beta_2}$ is $3 \times 1$, and so on.

> **Note for Review**
> Pro-Tip: A preview of the vector version, to be worked out in detail when we implement it. The scalar rule "multiply by $\omega_3$" becomes "multiply by $\Omega_3^{\top}$", and the scalar rule "$\omega_k \cdot h_k$" becomes an outer product:
>
> $$
> \frac{\partial \ell_i}{\partial f_3} = 2(f_3 - y_i), \qquad \frac{\partial \ell_i}{\partial h_3} = \Omega_3^{\top}\,\frac{\partial \ell_i}{\partial f_3}, \qquad \frac{\partial \ell_i}{\partial \Omega_3} = \frac{\partial \ell_i}{\partial f_3}\, h_3^{\top}
> $$
>
> Check the shapes: $\Omega_3^{\top}$ is $3 \times 2$ times a $2 \times 1$ vector gives $3 \times 1$, which matches $h_3$. The outer product is $(2 \times 1)(1 \times 3) = 2 \times 3$, which matches $\Omega_3$.

Next, we implement backpropagation for a **shallow** network first, then take one example of a **deep** network and train it using the same algorithm.

---

## Practice Questions

**Question 1 — Re-architecting the network.**
In the network with layer sizes $3 \to 4 \to 5 \to 3 \to 2$ (67 parameters), suppose you insert an additional hidden layer of 6 neurons between the second and third hidden layers. Which of the existing weight matrices and bias vectors change shape, and what is the new total number of parameters? Also, how many extra steps does the backward chain gain?

**Question 2 — A dead weight.**
In the toy function, suppose $\omega_2 = 0$ at some point in training. Which of the gradients $\frac{\partial \ell_i}{\partial \beta_1}$, $\frac{\partial \ell_i}{\partial \omega_1}$, $\frac{\partial \ell_i}{\partial \beta_0}$, $\frac{\partial \ell_i}{\partial \omega_0}$ become zero? Is $\frac{\partial \ell_i}{\partial \omega_2}$ also forced to be zero? Use this to argue whether $\omega_2$ can ever "recover" during training.

**Question 3 — A flat spot in the chain.**
For the toy function, suppose a particular input produces $f_0 = \frac{\pi}{2}$. Which parameter gradients are guaranteed to vanish for this data point, and which are not? What does this tell you about how the *position* of a parameter in the network affects its learning signal?

**Question 4 — Counting the work.**
Suppose you computed each of the 8 parameter gradients in the toy function independently, by multiplying out all local derivatives from $\ell_i$ down to that parameter. Roughly how many local-derivative multiplications would you perform, compared with backpropagation where each intermediate gradient is computed once and reused? Generalise your counting to a chain with $L$ layers. How does the gap grow as the network gets deeper?

**Question 5 — Shapes as a guide.**
In the real network, you know $\frac{\partial \ell_i}{\partial f_2} \in \mathbb{R}^{3}$ and $\Omega_2$ is $3 \times 5$. Using only dimension matching and the pattern from the output layer, deduce what $\frac{\partial \ell_i}{\partial h_2}$ must look like (its shape and which matrix multiplies which vector), and what $\frac{\partial \ell_i}{\partial \Omega_2}$ must look like. Explain why a naive "multiply by $\Omega_2$" cannot be dimensionally correct.
