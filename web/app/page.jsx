import { Home, pageMetadata } from "./home.jsx";

export async function generateMetadata() {
  return pageMetadata("en");
}

export default function Page() {
  return <Home lang="en" />;
}
