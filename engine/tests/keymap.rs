use okkhor_engine::candidates;
#[test]
fn displayed_keys_follow_the_phonetic_parser() {
    let groups: serde_json::Value =
        serde_json::from_str(include_str!("../../ui/keymap.json")).unwrap();
    let mut differences = Vec::new();
    for group in groups.as_array().unwrap() {
        for item in group["items"].as_array().unwrap() {
            let raw = item[0].as_str().unwrap();
            let expected = item[1].as_str().unwrap();
            let actual = candidates(None, raw).into_iter().next().unwrap_or_default();
            if actual != expected {
                differences.push(format!("{raw} gives {actual}, expected {expected}"));
            }
        }
    }
    assert!(differences.is_empty(), "{}", differences.join("\n"));
}
