# Learn PayMatch

These lessons explain everything we build, in everyday words. You do not need to know anything before you start.

## What PayMatch does

Asha runs a tuition centre called Sharma Classes. At the start of each month, Asha sends every parent an invoice. An **invoice** is a paper that says "please pay this much".

Ramesh gets invoice INV-1042 for ₹1,500 and pays it by UPI. The bank then shows Asha one line: "₹1,500 received from RAMESH KUMAR".

Now Asha has to open a list, find Ramesh, and mark INV-1042 as paid. For one parent this is easy. For 200 parents it takes hours, and mistakes happen. Two parents may have paid the same amount. One may have paid from a relative's account.

PayMatch does this work. It reads the payment, finds the right invoice, and marks it as paid.

PayMatch never touches the money. Ramesh pays Asha directly. PayMatch only reads the message from the bank and matches it.

## The lessons

Read them in this order:

1. [Phase 0: Getting the workshop ready](phase-0.md)
2. [Phase 1: One payment, from start to end](phase-1.md), which grows as we build

A new lesson is added with every change.

## How to study with Cowork

1. Open the `2DaysProject` folder in Cowork.
2. Paste this message, and change the phase and lesson number:

```text
Read paymatch/docs/learn/HOW-TO-TEACH.md and follow its rules.
Then teach me Lesson 1 from paymatch/docs/learn/phase-1.md.
I am a beginner. Teach one small part at a time, with examples, and wait for me before you go on.
```

Cowork does not know what was said in Claude Code. The first line of that message is what makes it teach in the same simple way.
