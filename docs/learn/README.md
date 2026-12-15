# PayMatch notes

Short notes on everything we build, in simple English. Every technical word is explained the first time it appears.

## What PayMatch does

Small businesses in India get paid by UPI and bank transfer (NEFT). The bank shows a list of money received, and someone has to match each line to an invoice by hand.

PayMatch does the matching. Example: Ramesh pays ₹1,500 by UPI for invoice INV-1042 from Sharma Classes. PayMatch reads the bank's message, finds INV-1042 and marks it PAID.

PayMatch never holds the money. It only reads the bank's messages.

## The notes

1. [Phase 0: groundwork](phase-0.md)
2. [Phase 1: one payment end to end](phase-1.md), which grows as we build

## Studying with Cowork

Open the `2DaysProject` folder in Cowork and paste this message. Change the note number and the file.

```text
Read paymatch/docs/learn/HOW-TO-TEACH.md and follow it.
Then explain note 2 of paymatch/docs/learn/phase-1.md, one section at a time.
Explain every technical word in simple English, and wait for me after each section.
```

Cowork does not see our Claude Code chat. The first line makes it use the same style.
