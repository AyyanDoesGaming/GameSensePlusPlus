const assert = require("node:assert/strict");
const read = require("../../extension/tracker.js");

const examples = [
  ["Order confirmed\nEstimated delivery\n6:45 PM – 7:00 PM", "confirmed|6:45 PM-7:00 PM"],
  ["Your order is on the way!\nArriving in 10-15 min", "driving|10-15 min"],
  ["Your order has been delivered", "delivered|"],
  ["Order canceled", "canceled|"],
  ["Your order is being prepared", "preparing|"],
  ["Order placed\nPreparing\nOn the way\nDelivered", ""],
  ["Order placed\nPreparing\nOn the way\nDelivered\nEstimated arrival\n7:25 PM", "eta|7:25 PM"],
  ["Your driver is nearby", "near|"],
  ["You will receive a message when your order has been delivered.", ""],
  ["Delivery address\n123 Example Street", ""],
  ["Enjoy your meal!", "delivered|"]
];
for (const [input, expected] of examples) assert.equal(read(input), expected);
console.log(examples.length + " Grubhub parser cases passed");
