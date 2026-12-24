/** Waits until something is so, as an informer or a controller works on threads of its own. */
export async function eventually(condition: () => boolean): Promise<void> {
    for (let attempt = 0; attempt < 200; attempt++) {
        if (condition()) {
            return;
        }
        await new Promise<void>(resolve => setTimeout(() => resolve(), 100));
    }
    throw new Error("Not so after 20 seconds");
}
