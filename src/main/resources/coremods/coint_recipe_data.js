function initializeCoreMod() {
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var MethodInsnNode = Java.type('org.objectweb.asm.tree.MethodInsnNode');
    var InsnNode = Java.type('org.objectweb.asm.tree.InsnNode');

    var LOADER_OWNER = 'com/coint/recipes/CointMultiblockRecipes';

    return {
        'coint_recipe_data': {
            'target': {
                'type': 'CLASS',
                'name': 'com.gtocore.data.Data'
            },
            'transformer': function (classNode) {
                var method = null;
                for (var i = 0; i < classNode.methods.size(); i++) {
                    var candidate = classNode.methods.get(i);
                    if (candidate.name === 'commonInit' && candidate.desc === '()V') {
                        method = candidate;
                        break;
                    }
                }
                if (method === null) {
                    throw new Error('Required method not found: com.gtocore.data.Data#commonInit()V');
                }

                var finishCall = null;
                for (var insn = method.instructions.getFirst(); insn !== null; insn = insn.getNext()) {
                    if (insn.getOpcode() === Opcodes.INVOKESTATIC
                            && insn.owner === 'com/gtolib/api/recipe/RecipeBuilder'
                            && insn.name === 'finish') {
                        finishCall = insn;
                        break;
                    }
                }
                if (finishCall === null) {
                    throw new Error('RecipeBuilder.finish() call not found in Data#commonInit()V');
                }

                // Load COINT multiblock recipes before GTOCore bakes its recipe index,
                // otherwise machines cannot find them (EMI still can, it reads the map).
                method.instructions.insertBefore(finishCall, new MethodInsnNode(
                    Opcodes.INVOKESTATIC, LOADER_OWNER, 'reload', '()I', false));
                method.instructions.insertBefore(finishCall, new InsnNode(Opcodes.POP));

                // Mark the index as baked: runtime re-registration would leave the
                // search index stale, so reloads must not touch the GT recipe map.
                method.instructions.insert(finishCall, new MethodInsnNode(
                    Opcodes.INVOKESTATIC, LOADER_OWNER, 'markBaked', '()V', false));

                print('[COINT] multiblock recipe loader hooked before RecipeBuilder.finish()');
                return classNode;
            }
        }
    };
}
