import ZenApp from "../components/ZenApp.jsx";
import catalogue from "../lib/catalogue.json";
import knowledge from "../lib/knowledge-base.json";

export default function Page() {
  return <ZenApp catalogue={catalogue} knowledge={knowledge} homeSite="https://terhon.com" />;
}
