"use strict";

const $ = id => document.getElementById(id);
const storageKey = "vitasync-web-v1";
const defaults = { water: 2000, food: 2000, steps: 8000 };
const types = {
  food: { title: "Food", named: true, fields: [["kcal","Calories (kcal)",0,15000,1],["protein","Protein (g)",0,1000,.1]] },
  water: { title: "Water", fields: [["ml","Water (ml)",1,10000,1]] },
  steps: { title: "Steps", fields: [["steps","Steps",1,150000,1]] },
  exercise: { title: "Workout", named: true, fields: [["minutes","Duration (minutes)",1,1440,1]] },
  weight: { title: "Weight", fields: [["kg","Weight (kg)",1,700,.1]] },
  sleep: { title: "Sleep", fields: [["hours","Sleep (hours)",.1,24,.1]] },
  checkin: { title: "Mood and energy", fields: [["mood","Mood (1–5)",1,5,1],["energy","Energy (1–5)",1,5,1]] },
  journal: { title: "Journal", named: true, fields: [["note","Journal entry"]] }
};
const fresh = () => ({ goals: { ...defaults }, entries: [] });
const dateInput = $("selected-date");
const dialog = $("entry-dialog");
const form = $("entry-form");
const goals = $("goals");
const kindInput = $("entry-kind");
const numbers = new Intl.NumberFormat(undefined, {maximumFractionDigits: 1});
let state = fresh();
let editing = null;
let toastTimer;

function toast(message) {
  const status = $("notice");
  status.textContent = message;
  status.hidden = false;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => { status.hidden = true; }, 4300);
}

try {
  const saved = localStorage.getItem(storageKey);
  if (saved) {
    const parsed = JSON.parse(saved);
    if (!parsed.goals || !Array.isArray(parsed.entries)) throw new Error("Invalid record");
    state = parsed;
  }
} catch {
  toast("Saved web data could not be opened.");
  for (const id of ["open-entry", "add-water", "clear-data"]) $(id).disabled = true;
  for (const input of goals.elements) input.disabled = true;
}

function commit(next, message) {
  try {
    localStorage.setItem(storageKey, JSON.stringify(next));
  } catch {
    toast("This browser could not save the change. Check its storage settings.");
    return false;
  }
  state = next;
  render();
  toast(message);
  return true;
}

function dayKey(date = new Date()) {
  const two = n => String(n).padStart(2, "0");
  return [date.getFullYear(), two(date.getMonth() + 1), two(date.getDate())].join("-");
}

function localDate(day) {
  return new Date(day + "T12:00:00");
}

function create(tag, text) {
  const node = document.createElement(tag);
  if (text !== undefined) node.textContent = text;
  return node;
}

function amount(value, units) {
  return numbers.format(value) + " " + units;
}

function button(label, action) {
  const control = create("button", label);
  control.type = "button";
  control.className = "outline";
  control.addEventListener("click", action);
  return control;
}

function saveEntry(entry) {
  const keep = state.entries.filter(item => item.id !== entry.id &&
    ((entry.kind !== "weight" && entry.kind !== "sleep") || item.day !== entry.day || item.kind !== entry.kind));
  return commit({ ...state, entries: [entry, ...keep] }, "Entry saved.");
}

function render() {
  const day = dateInput.value;
  const entries = state.entries.filter(entry => entry.day === day);
  const sum = (kind, field) => entries.filter(entry => entry.kind === kind)
    .reduce((total, entry) => total + (entry.values[field] || 0), 0);
  const water = sum("water","ml");
  const food = sum("food","kcal");
  const steps = sum("steps","steps");
  $("day-label").textContent = localDate(day).toLocaleDateString(undefined, { weekday:"long", month:"long", day:"numeric" });
  $("hero-value").textContent = numbers.format(water);
  $("hero-progress").setAttribute("stroke-dasharray", Math.min(100, 100 * water / state.goals.water) + " 100");
  for (const [key,value,unit] of [["water",water,"ml"],["food",food,"kcal"],["steps",steps,"steps"]]) {
    $(key + "-total").textContent = amount(value, unit) + " / " + numbers.format(state.goals[key]);
    $(key + "-progress").value = Math.min(1, value / state.goals[key]);
  }
  $("protein-total").textContent = amount(sum("food","protein"),"g protein");
  $("active-total").textContent = amount(sum("exercise","minutes"),"active min");
  $("empty").hidden = entries.length !== 0;
  $("entries").replaceChildren(...entries.map(entry => {
    const type = types[entry.kind];
    const row = create("li");
    const description = create("div");
    const details = type.fields.map(([key,label]) => key === "note" ? entry.values.note : label + " · " + numbers.format(entry.values[key]));
    description.append(create("strong", entry.name || type.title), create("small", details.join("  •  ")));
    const controls = create("div");
    controls.className = "actions";
    controls.append(button("Edit", () => openEntry(entry)), button("Delete", () => {
      if (confirm("Delete this entry?")) commit({ ...state, entries: state.entries.filter(item => item.id !== entry.id) }, "Entry deleted.");
    }));
    row.append(description, controls);
    return row;
  }));

  const start = localDate(day);
  start.setDate(start.getDate() - 6);
  const weights = state.entries.filter(entry => entry.kind === "weight" && entry.day >= dayKey(start) && entry.day <= day)
    .sort((a,b) => a.day.localeCompare(b.day));
  $("trend-summary").textContent = weights.length
    ? "7-day average · " + amount(weights.reduce((total,entry) => total + entry.values.kg,0) / weights.length,"kg")
    : "Log a weight to see your trend for the seven days ending on this date.";
  const minimum = Math.min(...weights.map(entry => entry.values.kg));
  const maximum = Math.max(...weights.map(entry => entry.values.kg));
  $("trend-list").replaceChildren(...weights.map(entry => {
    const row = create("li");
    const bar = create("progress");
    bar.max = 1;
    bar.value = .15 + .85 * (entry.values.kg - minimum) / Math.max(maximum - minimum,.5);
    bar.setAttribute("aria-label", amount(entry.values.kg,"kg"));
    row.append(create("span", localDate(entry.day).toLocaleDateString(undefined,{month:"short",day:"numeric"})),
      bar, create("strong", amount(entry.values.kg,"kg")));
    return row;
  }));
}

function updateFields(values = {}) {
  const type = types[kindInput.value];
  form.elements.name.required = !!type.named;
  $("name-field").hidden = !type.named;
  $("entry-fields").replaceChildren(...type.fields.map(([key,name,min,max,step]) => {
    const label = create("label", name);
    const input = create(min === undefined ? "textarea" : "input");
    if (min === undefined) {
      input.rows = 4;
      input.maxLength = 4000;
    } else {
      input.type = "number";
      input.min = min;
      input.max = max;
      input.step = step;
    }
    input.name = key;
    input.required = true;
    input.value = values[key] ?? "";
    label.append(input);
    return label;
  }));
}

function openEntry(entry = null) {
  editing = entry;
  $("entry-title").textContent = entry ? "Edit entry" : "Quick log";
  kindInput.value = entry?.kind || "food";
  kindInput.disabled = !!entry;
  form.elements.name.value = entry?.name || "";
  updateFields(entry?.values);
  dialog.showModal();
}

for (const [value,type] of Object.entries(types)) {
  const option = create("option",type.title);
  option.value = value;
  kindInput.append(option);
}
dateInput.value = dayKey();
dateInput.max = dayKey();
for (const key of Object.keys(defaults)) goals.elements[key].value = state.goals[key];
dateInput.addEventListener("change", () => {
  if (!dateInput.value || dateInput.value > dateInput.max) dateInput.value = dayKey();
  render();
});
$("open-entry").addEventListener("click", () => openEntry());
$("close-entry").addEventListener("click", () => dialog.close());
kindInput.addEventListener("change", () => updateFields());
$("add-water").addEventListener("click", () => saveEntry({
  id: crypto.randomUUID(), kind:"water", day:dateInput.value, values:{ml:250}
}));
form.addEventListener("submit", event => {
  event.preventDefault();
  const kind = kindInput.value;
  const name = types[kind].named ? form.elements.name.value.trim() : "";
  const values = Object.fromEntries(types[kind].fields.map(([key]) => {
    const field = form.elements[key];
    return [key, field.type === "number" ? field.valueAsNumber : field.value.trim()];
  }));
  if ((types[kind].named && !name) || (kind === "journal" && !values.note)) {
    toast("Please enter the name or journal text.");
    return;
  }
  if (saveEntry({ id:editing?.id || crypto.randomUUID(), day:editing?.day || dateInput.value, kind,name,values })) dialog.close();
});
goals.addEventListener("submit", event => {
  event.preventDefault();
  commit({ ...state, goals:Object.fromEntries(Object.keys(defaults).map(key => [key, goals.elements[key].valueAsNumber])) }, "Goals saved.");
});
$("export").addEventListener("click", () => {
  const file = new Blob([JSON.stringify({ format:"vitasync-web-v1", ...state },null,2)],{type:"application/json"});
  const url = URL.createObjectURL(file);
  const link = create("a");
  link.href = url;
  link.download = "VitaSync-web-" + dayKey() + ".json";
  link.click();
  setTimeout(() => URL.revokeObjectURL(url),1000);
});
$("clear-data").addEventListener("click", () => {
  if (confirm("Clear every VitaSync web entry and reset the web goals?") && commit(fresh(), "Web data cleared.")) {
    for (const key of Object.keys(defaults)) goals.elements[key].value = defaults[key];
  }
});
render();
