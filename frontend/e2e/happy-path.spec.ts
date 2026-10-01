import { expect, test, type Browser, type Page } from "@playwright/test";

// One run = fresh users (unique names), so it works on any local database, seeded or not.
const MAILPIT = "http://localhost:8025";
const PASSWORD = "Password123";
const run = Date.now().toString(36);

test("owner builds a car task end to end and a friend joins by invitation", async ({ browser }) => {
  const owner = await signUp(browser, `e2e_owner_${run}`);

  // Create car
  await owner.getByRole("link", { name: "Add car" }).first().click();
  await owner.getByLabel("Brand").fill("Volkswagen");
  await owner.getByLabel("Model").fill("Golf");
  await owner.getByLabel("Year").fill("1991");
  await owner.getByRole("button", { name: "Add car" }).click();
  await expect(owner.getByRole("heading", { name: /Volkswagen Golf/ })).toBeVisible();
  const carUrl = owner.url();

  // Task (Exterior is the default category)
  await owner.getByRole("button", { name: "Add task" }).click();
  await owner.getByLabel("Title").fill("Replace the wiper blades");
  await owner.getByRole("dialog").getByRole("button", { name: "Add task" }).click();
  await owner.getByRole("link", { name: /Replace the wiper blades/ }).click();
  await expect(owner.getByRole("heading", { name: "Replace the wiper blades" })).toBeVisible();

  // Items: a part that isn't available yet keeps the task TODO; ticking it makes it READY
  await owner.getByRole("button", { name: "Add part" }).click();
  await owner.getByRole("dialog").getByLabel("Name").fill("Wiper blade");
  await owner.getByRole("dialog").getByRole("button", { name: "Add" }).click();
  await expect(owner.getByText("To do", { exact: true })).toBeVisible();
  await owner.getByRole("checkbox", { name: "Wiper blade available" }).click();
  await expect(owner.getByText("Ready", { exact: true })).toBeVisible();

  // Schedule (the sheet's defaults), start, complete
  await owner.getByRole("button", { name: "Schedule" }).click();
  await owner.getByRole("dialog").getByRole("button", { name: "Schedule" }).click();
  await expect(owner.getByText("Scheduled", { exact: true })).toBeVisible();
  await owner.getByRole("button", { name: "Start" }).click();
  await expect(owner.getByText("In progress", { exact: true })).toBeVisible();
  await owner.getByRole("button", { name: "Complete" }).click();
  await owner.getByRole("alertdialog").getByRole("button", { name: "Complete task" }).click();
  await expect(owner.getByText("Completed", { exact: true })).toBeVisible();

  // Invite
  await owner.goto(`${carUrl}/members`);
  await owner.getByRole("button", { name: "Create invitation link" }).click();
  const inviteUrl = await owner.getByLabel("Invitation link").inputValue();
  expect(inviteUrl).toContain("/invite/");

  // A friend signs up, opens the link and joins
  const friend = await signUp(browser, `e2e_friend_${run}`);
  await friend.goto(new URL(inviteUrl).pathname);
  await friend.getByRole("button", { name: "Join car" }).click();
  await expect(friend.getByRole("heading", { name: /Volkswagen Golf/ })).toBeVisible();
  await expect(friend.getByText("2 members")).toBeVisible();
});

/** Register → verification email in Mailpit → verify → log in. Returns a page on the dashboard. */
async function signUp(browser: Browser, username: string): Promise<Page> {
  const page = await (await browser.newContext()).newPage();
  const email = `${username}@fixbox.test`;
  await page.goto("/register");
  await page.getByLabel("Username").fill(username);
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByRole("button", { name: "Create account" }).click();
  await expect(page.getByText("Check your email")).toBeVisible();

  const token = await verificationToken(page, email);
  await page.goto(`/verify-email?token=${token}`);
  await expect(page.getByText("Email verified")).toBeVisible();

  await page.goto("/login");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByRole("button", { name: "Log in" }).click();
  await expect(page.getByRole("heading", { name: "My cars" })).toBeVisible();
  return page;
}

async function verificationToken(page: Page, email: string): Promise<string> {
  let body = "";
  await expect(async () => {
    const search = await page.request.get(`${MAILPIT}/api/v1/search`, {
      params: { query: `to:"${email}"` },
    });
    const { messages } = (await search.json()) as { messages: { ID: string }[] };
    expect(messages.length).toBeGreaterThan(0);
    const message = await page.request.get(`${MAILPIT}/api/v1/message/${messages[0].ID}`);
    body = ((await message.json()) as { HTML: string }).HTML;
  }).toPass({ timeout: 15_000 });
  const token = /verify-email\?token=([\w-]+)/.exec(body)?.[1];
  expect(token, "verification link in the email").toBeTruthy();
  return token!;
}
