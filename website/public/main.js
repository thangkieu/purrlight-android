// The review on the homepage: the app's sample highlights and first-time gaps. Nothing is saved or sent.
const WH = ["Wuthering Heights", "Emily Brontë"];
const PP = ["Pride and Prejudice", "Jane Austen"];
const HIGHLIGHTS = [
  [PP, "It is a truth universally acknowledged, that a single man in possession of a good fortune, must be in want of a wife."],
  [WH, "Whatever our souls are made of, his and mine are the same."],
  [PP, "I declare after all there is no enjoyment like reading!"],
  [WH, "Proud people breed sad sorrows for themselves."],
  [WH, "I have dreamt in my life, dreams that have stayed with me ever after, and changed my ideas…"],
];
const REACTIONS = {
  again: ["squint", "No worries, again tomorrow."],
  good: ["happy", "Purrfect. See you in 3 days."],
  easy: ["star", "Too easy! Back in 7 days."],
};

const $ = (id) => document.getElementById(id);
const paws = [...$("paws").children];
let at = 0;

function show() {
  const [[book, author], text] = HIGHLIGHTS[at];
  $("book").textContent = book;
  $("author").textContent = author;
  $("quote").textContent = text;
  paws.forEach((paw, i) => {
    paw.className = i < at ? "done" : i === at ? "now" : "";
  });
  $("paws").setAttribute("aria-label", `Highlight ${at + 1} of ${HIGHLIGHTS.length}`);
  // Taking the class off and on again restarts the highlighter stroke.
  $("quote").classList.remove("sweep");
  void $("quote").offsetWidth;
  $("quote").classList.add("sweep");
}

function react(cat, words) {
  $("cat").src = `/assets/cat-${cat}.webp`;
  $("say").textContent = words;
}

$("rate").addEventListener("click", (event) => {
  const button = event.target.closest("button");
  if (!button) return;
  react(...REACTIONS[button.dataset.grade]);
  at += 1;
  if (at < HIGHLIGHTS.length) return show();
  paws.forEach((paw) => (paw.className = "done"));
  $("paws").setAttribute("aria-label", "All 5 highlights done");
  react("sleep", "All 5 done. The cat’s napping.");
  $("rate").hidden = true;
  $("restart").hidden = false;
  $("restart").focus();
});

$("restart").addEventListener("click", () => {
  at = 0;
  react("idle", "Mrrp. 5 for today.");
  $("restart").hidden = true;
  $("rate").hidden = false;
  show();
  $("rate").querySelector("button").focus();
});

$("rate").hidden = false;
show();
